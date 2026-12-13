"""Merge worker findings: dedupe, group repeats, rank, write JSON + Markdown.

  python .ai-review/scripts/merge.py <run-folder> --name pr-12
  python .ai-review/scripts/merge.py <run-folder> --name pr-12 --render-only
  python .ai-review/scripts/merge.py --mark-reviewed      # remember HEAD for incremental review
  python .ai-review/scripts/merge.py --mark-audited       # remember HEAD for --changed-since-last
"""
import argparse
import os
import re
import sys
from collections import Counter, defaultdict
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from common import (RESULTS, SEVERITIES, git, load_state, read_json, repo_root,  # noqa: E402
                    save_state, write_json, norm_scope)

RANK = {s: i for i, s in enumerate(SEVERITIES)}
WORD = re.compile(r"[a-z]{3,}")


def words(s):
    return set(WORD.findall(s.lower()))


def similar(a, b):
    """Same problem? Be strict: losing a real finding is worse than keeping a near-duplicate.
    Same worker: needs almost identical wording. Different workers (two models): allow one
    summary to be a rewording of the other (its words contained in the other's) or a close match.
    Findings that each name something the other does not ("...on user" vs "...on order") stay apart."""
    wa, wb = words(a["summary"]), words(b["summary"])
    if not wa or not wb:
        return False
    jac = len(wa & wb) / len(wa | wb)
    if a.get("source") == b.get("source"):
        return jac >= 0.85
    return jac >= 0.8 or (jac >= 0.5 and (wa <= wb or wb <= wa))


def pattern(s):
    """Normalize a summary so the same problem in many places groups together."""
    s = re.sub(r"`[^`]*`|'[^']*'|\"[^\"]*\"|\d+", "_", s.lower())
    return " ".join(sorted(words(s)))


def dedupe(findings):
    by_file = defaultdict(list)
    for f in findings:
        by_file[f["file"]].append(f)
    merged = []
    for file, items in by_file.items():
        items.sort(key=lambda f: f["line"])
        clusters = []
        for f in items:
            for c in clusters:
                if abs(c[0]["line"] - f["line"]) <= 3 and similar(c[0], f):
                    c.append(f)
                    break
            else:
                clusters.append([f])
        for c in clusters:
            best = min(c, key=lambda f: (RANK[f["severity"]], -len(f.get("why", ""))))
            out = dict(best)
            out["severity"] = min((f["severity"] for f in c), key=RANK.get)
            out["suggestion"] = max((f.get("suggestion", "") for f in c), key=len)
            out["sources"] = sorted({f.get("source", "self") for f in c})
            out["agreement"] = len({s.split("-")[0] for s in out["sources"]})
            out.pop("source", None)
            merged.append(out)
    return merged


def group_repeats(findings, min_count=3):
    groups = defaultdict(list)
    for f in findings:
        groups[(f["category"], pattern(f["summary"]))].append(f)
    out = []
    for items in groups.values():
        if len(items) >= min_count and len({f["file"] for f in items}) > 1:
            head = dict(min(items, key=lambda f: RANK[f["severity"]]))
            head["locations"] = [f"{f['file']}:{f['line']}" for f in items]
            head["summary"] = f"{head['summary']} ({len(items)} places)"
            head["sources"] = sorted({s for f in items for s in f["sources"]})
            out.append(head)
        else:
            out.extend(items)
    return out


def key(f):
    return (f["file"], f["line"], f["summary"][:60])


def render(data):
    fs = [f for f in data["findings"] if f.get("verified") is not False and f.get("status") != "rejected"]
    counts = Counter(f["severity"] for f in fs)
    folders = Counter(f["file"].split("/")[0] for f in fs)
    lines = [f"# Review: {data['name']}", "",
             f"Commit `{data['head'][:8]}` · branch `{data['branch']}` · {data['mode']} · "
             f"{len(fs)} finding(s)", "",
             "| Severity | Count |", "|---|---|"]
    lines += [f"| {s} | {counts.get(s, 0)} |" for s in SEVERITIES]
    if data["mode"] == "repo" and folders:
        lines += ["", "| Folder | Findings |", "|---|---|"]
        lines += [f"| `{k}` | {v} |" for k, v in folders.most_common(15)]
    for sev in SEVERITIES:
        group = [f for f in fs if f["severity"] == sev]
        if not group:
            continue
        lines += ["", f"## {sev.capitalize()} ({len(group)})", ""]
        for f in group:
            mark = "✅ " if f.get("verified") else ""
            status = f" _[{f['status']}]_" if f.get("status") else ""
            lines.append(f"- {mark}**#{f['id']}** `{f['file']}:{f['line']}` [{f['category']}] "
                         f"{f['summary']}{status}")
            if f.get("why"):
                lines.append(f"  - Why: {f['why']}")
            if f.get("suggestion"):
                lines.append(f"  - Fix: {f['suggestion']}")
            if f.get("locations"):
                lines.append(f"  - Also at: {', '.join(f['locations'][:20])}")
            if f.get("agreement", 1) > 1:
                lines.append(f"  - Found by {f['agreement']} models: {', '.join(f['sources'])}")
    dropped = len(data["findings"]) - len(fs)
    if dropped:
        lines += ["", f"_{dropped} finding(s) dropped after verification._"]
    return "\n".join(lines) + "\n"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("run", nargs="?")
    ap.add_argument("--name")
    ap.add_argument("--render-only", action="store_true")
    ap.add_argument("--mark-reviewed", action="store_true")
    ap.add_argument("--mark-audited", action="store_true")
    ap.add_argument("--scope", help="with --mark-audited: the folder that was audited (omit for the whole repo)")
    a = ap.parse_args()

    os.chdir(repo_root())
    if a.mark_reviewed or a.mark_audited:
        state = load_state()
        head = git("rev-parse", "HEAD").strip()
        if git("status", "--porcelain").strip():
            print("WARNING: uncommitted changes exist. They were reviewed, but the saved point is the "
                  "last commit, so they will be reviewed again next time. Commit first, then run this.")
        if a.mark_reviewed:
            state["last_reviewed"][git("rev-parse", "--abbrev-ref", "HEAD").strip()] = head
        if a.mark_audited:
            state["audited"][norm_scope(a.scope)] = head
        save_state(state)
        print(f"Saved {head[:8]}")
        return
    if not a.run or not a.name:
        sys.exit("Give <run-folder> and --name.")
    # Names like "pr-feature/x" must not create nested folders.
    a.name = re.sub(r"[^A-Za-z0-9._-]+", "-", a.name).strip("-.") or "report"

    run = Path(a.run)
    target = RESULTS / f"{a.name}.json"
    if a.render_only:
        data = read_json(target)
    else:
        manifest = read_json(run / "manifest.json")
        raw = []
        for p in sorted((run / "out").glob("*.json")):
            if ".summary." in p.name:
                continue
            try:
                items = read_json(p)
            except ValueError as e:
                print(f"skipping {p.name}: not valid JSON ({e})")
                continue
            parts = p.stem.split(".")          # c001.review.<cli>-<tier>  or  self
            src = parts[-1] if len(parts) == 3 else "self-main"
            for f in items if isinstance(items, list) else []:
                f.setdefault("source", src)
                f["file"] = str(f.get("file", "")).replace("\\", "/")
                raw.append(f)
        findings = group_repeats(dedupe(raw))
        findings.sort(key=lambda f: (RANK[f["severity"]], f["file"], f["line"]))
        old = {key(f): f for f in read_json(target)["findings"]} if target.exists() else {}
        for i, f in enumerate(findings, 1):
            f["id"] = i
            prev = old.get(key(f))
            if prev:
                for k in ("verified", "status", "note"):
                    if k in prev:
                        f[k] = prev[k]
        data = {"name": a.name, "mode": manifest["mode"], "head": manifest["head"],
                "branch": manifest["branch"], "run": str(run), "raw_count": len(raw),
                "findings": findings}
        write_json(target, data)
    md = RESULTS / f"{a.name}.md"
    md.write_text(render(data), encoding="utf-8")
    c = Counter(f["severity"] for f in data["findings"])
    print(f"{len(data['findings'])} finding(s) from {data.get('raw_count', '?')} raw: "
          + ", ".join(f"{s}={c.get(s, 0)}" for s in SEVERITIES))
    print(f"JSON {target}\nMD   {md}")


if __name__ == "__main__":
    main()
