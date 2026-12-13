"""Run cheap/strong model workers over chunks in parallel, on any CLI.

  python .ai-review/scripts/run-workers.py <run-folder> --task review|summary
         [--cli auto|claude|gemini|codex|mock] [--tier cheap|strong] [--model NAME]
         [--focus quick|deep] [--only-risky] [--parallel N]

Each worker gets: worker prompt + one chunk. Output JSON goes to <run>/out/.
Chunks that already have output are skipped, so re-running resumes.
"""
import argparse
import json
import os
import shutil
import re
import subprocess
import sys
import tempfile
import time
from concurrent.futures import ThreadPoolExecutor, as_completed
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from common import AIR, CATEGORIES, SEVERITIES, load_config, read_json, write_json  # noqa: E402

CLIS = ["claude", "gemini", "codex"]
# Used when a project's older config.json has no "worker_args": workers get read-only tools.
DEFAULT_WORKER_ARGS = {"claude": ["--tools", "Read,Grep,Glob", "--strict-mcp-config"],
                       "gemini": [], "codex": []}


def detect_cli(wanted, cfg):
    wanted = wanted if wanted != "auto" else (os.environ.get("AI_REVIEW_CLI") or cfg.get("default_cli", "auto"))
    if wanted == "mock":
        return "mock"
    if wanted != "auto":
        if not shutil.which(wanted):
            sys.exit(f"'{wanted}' CLI not found on PATH. Install it or pass --cli with another tool.")
        return wanted
    for c in CLIS:
        if shutil.which(c):
            return c
    sys.exit("No claude, gemini or codex CLI found on PATH.")


def build_cmd(cli, model, out_file, extra=()):
    """`extra` = per-CLI hardening flags from config `worker_args` (e.g. turn tools off)."""
    exe = shutil.which(cli)
    if cli == "claude":
        return [exe, "-p", "--model", model, *extra]
    if cli == "gemini":
        return [exe, "-m", model, *extra, "-p", "Do the task described in the input above. Reply with JSON only."]
    if cli == "codex":
        return [exe, "exec", "-m", model, "--sandbox", "read-only", "--skip-git-repo-check",
                "--output-last-message", out_file, *extra, "-"]
    raise ValueError(cli)


def extract_json(text, task="review"):
    """Find the model's answer in its output: the first JSON value shaped like the task's
    answer. A non-empty answer beats an earlier empty one; anything else (e.g. '[1]' in a
    sentence) is ignored, and finding nothing raises so the worker retries."""
    text = text.strip()
    if text.startswith("```"):
        text = text.split("\n", 1)[-1].rsplit("```", 1)[0]
    dec = json.JSONDecoder()
    empty = None
    i = 0
    while i < len(text):
        if text[i] in "[{":
            try:
                val, end = dec.raw_decode(text[i:])
            except ValueError:
                i += 1
                continue
            if fits(val, task):
                if not is_empty(val):
                    return val
                if empty is None:
                    empty = val
            i += end          # skip past this value; brackets inside it are not new candidates
            continue
        i += 1
    if empty is not None:
        return empty
    raise ValueError(f"no JSON of the expected shape for '{task}' found in output")


def fits(val, task):
    """Does this JSON value look like a real answer for the task (not e.g. a '[1]' in prose)?"""
    if task == "summary":
        return isinstance(val, dict) and isinstance(val.get("files"), list)
    if isinstance(val, dict):
        val = val.get("findings")
    if not isinstance(val, list):
        return False
    # empty is a valid answer; otherwise at least one real finding (clean_findings drops bad items)
    return not val or any(isinstance(f, dict) and f.get("file") and f.get("summary") for f in val)


def is_empty(val):
    if isinstance(val, dict):
        val = val.get("files", val.get("findings"))
    return not val


def norm_path(p):
    p = str(p).replace("\\", "/")
    return p[2:] if p.startswith("./") else p


def clean_findings(data):
    if isinstance(data, dict):
        data = data.get("findings", [])
    if not isinstance(data, list):
        raise ValueError("expected a JSON array of findings")
    out = []
    for f in data:
        if not isinstance(f, dict) or not f.get("file") or not f.get("summary"):
            continue
        try:
            line = int(f.get("line") or 1)
        except (TypeError, ValueError):
            line = 1
        sev = str(f.get("severity", "minor")).lower()
        cat = str(f.get("category", "bug")).lower()
        out.append({
            "file": norm_path(f["file"]),
            "line": max(line, 1),
            **({"end_line": int(f["end_line"])} if str(f.get("end_line", "")).isdigit() else {}),
            "severity": sev if sev in SEVERITIES else "minor",
            "category": cat if cat in CATEGORIES else "maintainability",
            "summary": str(f["summary"]).strip(),
            "why": str(f.get("why", "")).strip(),
            "suggestion": str(f.get("suggestion", "")).strip(),
        })
    return out


def clean_summary(data):
    if not isinstance(data, dict) or "files" not in data:
        raise ValueError("expected {files:[...], risks:[...]}")
    return {"files": data.get("files", []), "risks": data.get("risks", [])}


_WARNED = set()
UNSUPPORTED = re.compile(r"unknown (option|argument|flag)|unrecognized|unexpected argument|invalid option|no such option",
                         re.I)
RATE_LIMIT = re.compile(r"429|rate.?limit|quota|resource.?exhausted|overloaded|too many requests", re.I)


def call_model(cli, model, prompt, timeout, extra=()):
    if cli == "mock":
        return "[]" if "Review worker" in prompt else '{"files":[],"risks":[]}'
    fd, out_file = tempfile.mkstemp(suffix=".txt")
    os.close(fd)
    try:
        for args in ((extra, ()) if extra else ((),)):
            r = subprocess.run(build_cmd(cli, model, out_file, args), input=prompt, capture_output=True,
                               text=True, encoding="utf-8", errors="replace", timeout=timeout)
            last = Path(out_file).read_text(encoding="utf-8", errors="replace") if cli == "codex" else ""
            if r.returncode != 0 and not last.strip() and args and UNSUPPORTED.search(r.stderr or ""):
                if cli not in _WARNED:
                    _WARNED.add(cli)
                    print(f"WARNING: this {cli} version rejected the restriction flags {list(args)}. "
                          f"Workers now run with the project's normal tool permissions. "
                          f"Update worker_args.{cli} in .ai-review/config.json.", file=sys.stderr)
                continue                       # retry once without the extra flags
            break
        if r.returncode != 0 and not last.strip():
            raise RuntimeError(f"{cli} exited {r.returncode}: {(r.stderr or r.stdout)[-800:]}")
        return last.strip() or r.stdout
    finally:
        try:
            os.remove(out_file)
        except OSError:
            pass


def work(chunk, run, task, cli, model, tier, focus, timeout, extra=(), wait=5):
    tag = f"{chunk['id']}.{task}.{cli}-{tier}"
    out = run / "out" / f"{tag}.json"
    if out.exists():
        return tag, "skipped (done)"
    worker = (AIR / "prompts" / f"{task}-worker.md").read_text(encoding="utf-8")
    body = (run / "chunks" / f"{chunk['id']}.txt").read_text(encoding="utf-8")
    prompt = f"{worker}\n\n---\nFOCUS: {focus}\nFILES: {', '.join(chunk['files'])}\n\nCHUNK:\n{body}\n"
    clean = clean_findings if task == "review" else clean_summary
    err = None
    for attempt in range(2):
        try:
            text = call_model(cli, model, prompt, timeout, extra)
            data = clean(extract_json(text, task))
            if task == "review":
                for f in data:
                    f["source"] = f"{cli}-{tier}"
            write_json(out, data)
            n = len(data) if task == "review" else len(data["files"])
            return tag, f"ok ({n})"
        except Exception as e:  # noqa: BLE001 - report and retry once
            err = e
            prompt += "\n\nYour previous reply was not valid JSON for the required shape. Reply with JSON only."
            if attempt == 0:                   # back off before the retry; longer when rate limited
                time.sleep(wait * (4 if RATE_LIMIT.search(str(e)) else 1))
    (run / "out" / f"{tag}.error.txt").write_text(str(err), encoding="utf-8")
    return tag, f"FAILED: {str(err)[:200]}"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("run")
    ap.add_argument("--task", choices=["review", "summary"], default="review")
    ap.add_argument("--cli", default="auto")
    ap.add_argument("--tier", choices=["cheap", "strong"], default="cheap")
    ap.add_argument("--model")
    ap.add_argument("--focus", choices=["quick", "deep"], default="quick")
    ap.add_argument("--only-risky", action="store_true")
    ap.add_argument("--parallel", type=int)
    a = ap.parse_args()

    cfg = load_config()
    run = Path(a.run)
    manifest = read_json(run / "manifest.json")
    cli = detect_cli(a.cli, cfg)
    model = a.model or ("mock" if cli == "mock" else cfg["tiers"][a.tier][cli])
    chunks = [c for c in manifest["chunks"] if c["risky"] or not a.only_risky]
    if not chunks:
        print("No chunks to run (none marked risky).")
        return
    par = a.parallel or cfg["max_parallel"]
    print(f"{len(chunks)} chunk(s) -> {cli} / {model} ({a.tier}, {a.task}, focus={a.focus}), {par} at a time")

    failed = 0
    with ThreadPoolExecutor(max_workers=par) as pool:
        futs = [pool.submit(work, c, run, a.task, cli, model, a.tier, a.focus, cfg["worker_timeout_sec"],
                            (cfg.get("worker_args") or DEFAULT_WORKER_ARGS).get(cli, []), cfg.get("retry_wait_sec", 5))
                for c in chunks]
        for f in as_completed(futs):
            tag, status = f.result()
            failed += status.startswith("FAILED")
            print(f"  {tag}: {status}")
    print(f"done. failed={failed}. Re-run the same command to retry failed chunks.")
    sys.exit(1 if failed == len(chunks) else 0)


if __name__ == "__main__":
    main()
