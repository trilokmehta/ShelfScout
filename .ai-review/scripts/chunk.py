"""Split a diff or the whole repo into review chunks.

  python .ai-review/scripts/chunk.py diff [--base main] [--since SHA] [--full]
  python .ai-review/scripts/chunk.py repo [--scope src/api] [--changed-since-last]

Writes .ai-review/results/runs/<stamp>-<mode>/{manifest.json, chunks/cNNN.txt}
and prints the run folder. Prints NO_CHANGES or SMALL when relevant.
"""
import argparse
import datetime as dt
import os
import re
import sys
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from common import (RESULTS, excluded, git, git_ok, group_key, load_config, load_state, norm_scope, git_z,  # noqa: E402
                    repo_root, risky, write_json)

MAX_FILE_BYTES = 400_000


def c_unquote(s):
    """Undo git's C-style quoting of a path ("a\\tb" or octal escapes), else return s."""
    if not (len(s) >= 2 and s[0] == '"' and s[-1] == '"'):
        return s
    out, i, body = bytearray(), 0, s[1:-1]
    esc = {"t": 9, "n": 10, "r": 13, '"': 34, "\\": 92, "a": 7, "b": 8, "f": 12, "v": 11}
    while i < len(body):
        ch = body[i]
        if ch == "\\" and i + 1 < len(body):
            nxt = body[i + 1]
            if nxt in "01234567":
                j = i + 1
                while j < len(body) and j < i + 4 and body[j] in "01234567":
                    j += 1
                out.append(int(body[i + 1:j], 8))
                i = j
                continue
            out.append(esc.get(nxt, ord(nxt)))
            i += 2
            continue
        out += ch.encode("utf-8")
        i += 1
    return out.decode("utf-8", errors="replace")


HEADER = re.compile(r'diff --git (?:"a/(?:[^"\\]|\\.)+"|a/\S.*?) ("b/(?:[^"\\]|\\.)+"|b/.+)$')


def split_diff(text):
    """Return list of (path, diff_text) per file."""
    files, cur, path = [], [], None
    for line in text.splitlines(keepends=True):
        if line.startswith("diff --git "):
            if cur:
                files.append((path, "".join(cur)))
            cur = [line]
            m = HEADER.match(line.rstrip("\n"))
            path = c_unquote(m.group(1))[2:] if m else line.split()[-1]
        else:
            cur.append(line)
    if cur:
        files.append((path, "".join(cur)))
    return files


HUNK = re.compile(r"^@@ -\d+(?:,\d+)? \+(\d+)(?:,\d+)? @@")


def number_diff(body):
    """Prefix each added/unchanged line of one file's diff with its NEW-file line number
    (`   42|`); removed lines get a blank number. Models are poor at counting lines from hunk
    headers, and GitHub rejects inline comments on lines that are not in the diff."""
    out, n, in_hunk = [], 0, False
    for ln in body.splitlines(keepends=True):
        m = HUNK.match(ln)
        if m:
            n, in_hunk = int(m.group(1)), True
            out.append(ln)
        elif not in_hunk or ln.startswith("\\"):
            out.append(ln)                              # file header / "\ No newline at end of file"
        elif ln.startswith("-"):
            out.append("     |" + ln)
        else:                                           # "+" or " " (context)
            out.append(f"{n:5d}|{ln}")
            n += 1
    return "".join(out)


def untracked_diff(root, path, skipped):
    """Build a new-file diff for an untracked text file, or None (reason goes to `skipped`)."""
    p = root / path
    try:
        if not p.is_file():
            skipped.append((path, "not a regular file"))
            return None
        if p.stat().st_size > MAX_FILE_BYTES:
            skipped.append((path, "too large"))
            return None
        raw = p.read_bytes()
    except OSError as e:
        skipped.append((path, f"unreadable ({e.__class__.__name__})"))
        return None
    if b"\0" in raw[:8000]:
        skipped.append((path, "binary"))
        return None
    lines = raw.decode("utf-8", errors="replace").splitlines()
    head = (f"diff --git a/{path} b/{path}\nnew file mode 100644\n--- /dev/null\n+++ b/{path}\n"
            f"@@ -0,0 +1,{len(lines)} @@\n")
    return head + "".join(f"+{ln}\n" for ln in lines)


def since_last_audit(files, audited):
    """Keep files that changed since the newest audit covering them, plus files no audit
    covered. An audit of "" (whole repo) covers everything; "src/api" covers files below it.
    Returns (files to audit, how many of them were never audited)."""
    changed, keep, never = {}, [], 0
    # newest audit = the one with the fewest commits between it and HEAD (counted once per audit)
    behind = {sha: int(git("rev-list", "--count", f"{sha}..HEAD", check=False).strip() or 10**9)
              for sha in set(audited.values())}
    for f in files:
        covering = [sha for scope, sha in audited.items()
                    if scope == "" or f.startswith(scope + "/")]
        if not covering:
            keep.append(f)
            never += 1
            continue
        sha = min(covering, key=behind.get)
        if sha not in changed:
            changed[sha] = set(git("diff", "--name-only", sha, check=False).splitlines())
        if f in changed[sha]:
            keep.append(f)
    return keep, never


def split_large(path, body, limit):
    """Split one file's diff by hunk when it is longer than the limit."""
    lines = body.splitlines(keepends=True)
    if len(lines) <= limit:
        return [body]
    header, hunks, cur = [], [], []
    for ln in lines:
        if ln.startswith("@@"):
            if cur:
                hunks.append(cur)
            cur = [ln]
        elif cur:
            cur.append(ln)
        else:
            header.append(ln)
    if cur:
        hunks.append(cur)
    parts, buf = [], []
    for h in hunks:
        if buf and len(buf) + len(h) > limit:
            parts.append("".join(header + buf))
            buf = []
        buf += h
    if buf:
        parts.append("".join(header + buf))
    return parts


def pack(items, limit, is_risky=lambda path: False):
    """items: list of (group, path, text). Fill chunks up to `limit` lines, keeping a folder
    together where possible. A new chunk starts when the next file would not fit, at a folder
    change once the chunk is at least half full, or when risky and normal code would mix
    (so the strong model only gets risky chunks)."""
    items.sort(key=lambda x: (not is_risky(x[1]), x[0], x[1]))
    chunks, cur, cur_lines, cur_group, cur_risky = [], [], 0, None, None
    for group, path, text in items:
        n = text.count("\n") + 1
        risky_now = is_risky(path)
        if cur and (cur_lines + n > limit
                    or risky_now != cur_risky
                    or (group != cur_group and cur_lines >= limit // 2)):
            chunks.append(cur)
            cur, cur_lines = [], 0
        cur.append((path, text))
        cur_lines += n
        cur_group, cur_risky = group, risky_now
    if cur:
        chunks.append(cur)
    return chunks


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("mode", choices=["diff", "repo"])
    ap.add_argument("--base")
    ap.add_argument("--since")
    ap.add_argument("--full", action="store_true")
    ap.add_argument("--scope")
    ap.add_argument("--changed-since-last", action="store_true")
    a = ap.parse_args()

    cfg = load_config()
    root = repo_root()
    os.chdir(root)
    state = load_state()
    limit = cfg["chunk_max_lines"]
    head = git("rev-parse", "HEAD").strip()
    branch = git("rev-parse", "--abbrev-ref", "HEAD").strip()
    items, info = [], {"mode": a.mode, "head": head, "branch": branch}
    skipped = []                                   # (path, reason) for files we could not read

    if a.mode == "diff":
        base = a.base or cfg["base_branch"]
        since = a.since
        if not since and not a.full:
            last = state["last_reviewed"].get(branch)
            if last and git_ok("merge-base", "--is-ancestor", last, "HEAD"):
                since = last
        start = since or git("merge-base", base, "HEAD").strip()
        info.update(base=base, start=start, incremental=bool(since))
        # Diff against the working tree: committed + uncommitted changes.
        text = git("diff", "--no-color", "-U5", start)
        diffs = split_diff(text)
        new_files = git_z("ls-files", "-z", "--others", "--exclude-standard")
        for path in new_files:                       # untracked files are part of the change
            body = untracked_diff(root, path, skipped)
            if body:
                diffs.append((path, body))
        dirty = [ln[3:] for ln in git("status", "--porcelain").splitlines()]
        info["uncommitted"] = len(dirty)
        for path, body in diffs:
            if not path or excluded(path, cfg["exclude"]):
                continue
            for part in split_large(path, number_diff(body), limit):
                items.append((group_key(path), path, part))
    else:
        scope = norm_scope(a.scope)
        files = git_z("ls-files", "-z", *(["--", scope] if scope else []))
        if a.changed_since_last:
            files, never = since_last_audit(files, state["audited"])
            info["never_audited"] = never
        info["scope"] = scope
        for path in files:
            if excluded(path, cfg["exclude"]):
                continue
            p = root / path
            try:
                if not p.is_file():
                    skipped.append((path, "not a regular file"))
                    continue
                if p.stat().st_size > MAX_FILE_BYTES:
                    skipped.append((path, "too large"))
                    continue
                raw = p.read_bytes()
            except OSError as e:
                skipped.append((path, f"unreadable ({e.__class__.__name__})"))
                continue
            if b"\0" in raw[:8000]:
                skipped.append((path, "binary"))
                continue
            text = raw.decode("utf-8", errors="replace")
            lines = text.splitlines(keepends=True)
            for i in range(0, len(lines), limit):
                body = "".join(f"{n:5d}|{ln}" for n, ln in enumerate(lines[i:i + limit], i + 1))
                items.append((group_key(path), path, f"=== FILE: {path} ===\n{body}"))

    if not items:
        print("NO_CHANGES")
        if skipped:
            print(f"NOTE: {len(skipped)} file(s) were not reviewed: "
                  + "; ".join(f"{p} ({why})" for p, why in skipped[:5]))
        return

    stamp = dt.datetime.now().strftime("%Y%m%d-%H%M%S")
    run = RESULTS / "runs" / f"{stamp}-{a.mode}"
    n = 2
    while run.exists():
        run = RESULTS / "runs" / f"{stamp}-{a.mode}-{n}"
        n += 1
    (run / "chunks").mkdir(parents=True, exist_ok=True)
    (run / "out").mkdir(exist_ok=True)

    manifest, total = [], 0
    for i, chunk in enumerate(pack(items, limit, lambda p: risky(p, cfg)), 1):
        cid = f"c{i:03d}"
        text = "\n".join(t for _, t in chunk)
        paths = sorted({p for p, _ in chunk})
        n = text.count("\n") + 1
        total += n
        (run / "chunks" / f"{cid}.txt").write_text(text, encoding="utf-8")
        manifest.append({"id": cid, "files": paths, "lines": n,
                         "risky": any(risky(p, cfg) for p in paths)})

    info.update(total_lines=total, chunks=manifest, created=stamp)
    write_json(run / "manifest.json", info)

    print(f"RUN {run}")
    print(f"mode={a.mode} chunks={len(manifest)} lines={total} "
          f"risky={sum(c['risky'] for c in manifest)}"
          + (f" incremental_from={info.get('start', '')[:8]}" if info.get("incremental") else ""))
    for c in manifest:
        flag = " [risky]" if c["risky"] else ""
        shown = ", ".join(c["files"][:3]) + (" ..." if len(c["files"]) > 3 else "")
        print(f"  {c['id']} {c['lines']:6d} lines{flag}  {shown}")
    if skipped:
        info["skipped"] = [f"{p} ({why})" for p, why in skipped]
        write_json(run / "manifest.json", info)
        print(f"NOTE: {len(skipped)} file(s) were not reviewed: "
              + "; ".join(info["skipped"][:5]) + (" ..." if len(skipped) > 5 else ""))
    if info.get("never_audited"):
        print(f"NOTE: {info['never_audited']} file(s) were never audited, so they are included in full.")
    if a.mode == "diff" and info.get("uncommitted"):
        print(f"UNCOMMITTED: {info['uncommitted']} uncommitted/untracked file(s) are included. "
              "Commit them before marking the review done, or they are reviewed again next time.")
    if a.mode == "diff" and total <= cfg["small_diff_lines"]:
        print("SMALL")


if __name__ == "__main__":
    main()
