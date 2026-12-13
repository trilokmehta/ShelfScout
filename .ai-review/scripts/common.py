"""Shared helpers for the ai-review scripts. Standard library only."""
import fnmatch
import json
import subprocess
import sys
from pathlib import Path

# File names can contain letters the Windows console code page cannot print; never crash on that.
for _stream in (sys.stdout, sys.stderr):
    try:
        _stream.reconfigure(encoding="utf-8", errors="replace")
    except (AttributeError, ValueError):
        pass

AIR = Path(__file__).resolve().parent.parent          # .ai-review/


def project_root():
    """The repo being reviewed. Results always go under <repo>/.ai-review/results, even when the
    kit runs from its own source folder (review-kit/core), so they never land next to the scripts."""
    return Path(subprocess.run(["git", "rev-parse", "--show-toplevel"], capture_output=True,
                               text=True, encoding="utf-8", errors="replace").stdout.strip())


RESULTS = project_root() / ".ai-review" / "results"
STATE = RESULTS / "state.json"

SEVERITIES = ["critical", "major", "minor", "nit"]
CATEGORIES = ["bug", "security", "performance", "error-handling", "concurrency", "data",
              "api", "test", "style", "maintainability", "docs"]


def git(*args, check=True):
    # core.quotepath=false: print non-ASCII file names as they are, not as "caf\303\251.js"
    r = subprocess.run(["git", "-c", "core.quotepath=false", *args], capture_output=True, text=True,
                       encoding="utf-8", errors="replace")
    if check and r.returncode != 0:
        sys.exit(f"git {' '.join(args)} failed: {r.stderr.strip()}")
    return r.stdout


def git_z(*args):
    """Run git with -z style output and return the NUL-separated items (raw, never quoted)."""
    return [x for x in git(*args).split("\0") if x]


def git_ok(*args):
    return subprocess.run(["git", *args], capture_output=True).returncode == 0


def repo_root():
    return Path(git("rev-parse", "--show-toplevel").strip())


def load_config():
    with open(AIR / "config.json", encoding="utf-8-sig") as f:
        return json.load(f)


def load_state():
    if STATE.exists():
        state = json.loads(STATE.read_text(encoding="utf-8-sig"))
        state.setdefault("last_reviewed", {})
        state.setdefault("audited", {})      # {scope: commit}; scope "" = the whole repo
        return state
    return {"last_reviewed": {}, "audited": {}}


def save_state(state):
    RESULTS.mkdir(parents=True, exist_ok=True)
    STATE.write_text(json.dumps(state, indent=2), encoding="utf-8")


def norm_scope(scope):
    """'' for the whole repo, otherwise a clean folder like 'src/api'."""
    s = (scope or "").replace("\\", "/").strip()
    while s.startswith("./"):
        s = s[2:]
    return s.strip("/")


def excluded(path, patterns):
    """Patterns:
      "dist/*"            folder at the repo root only (src/dist/x.ts is NOT excluded)
      "**/node_modules/*" folder at any depth
      "*.lock"            file name anywhere (patterns without "/" match the file name)
      "src/gen/*.ts"      full path glob from the repo root
    """
    p = path.replace("\\", "/")
    name = p.rsplit("/", 1)[-1]
    for pat in patterns:
        anywhere = pat.startswith("**/")
        if anywhere:
            pat = pat[3:]
        if pat.endswith("/*"):
            folder = pat[:-1]                      # "node_modules/"
            if p.startswith(folder) or (anywhere and f"/{folder}" in f"/{p}"):
                return True
        elif "/" not in pat:
            if fnmatch.fnmatch(name, pat):
                return True
        elif fnmatch.fnmatch(p, pat) or (anywhere and any(
                fnmatch.fnmatch(p[i + 1:], pat) for i, c in enumerate(p) if c == "/")):
            return True
    return False


def risky(path, cfg):
    p = path.replace("\\", "/").lower()
    return any(k.lower() in p for k in cfg.get("high_risk_paths", []))


def group_key(path):
    parts = path.replace("\\", "/").split("/")
    return "/".join(parts[:2]) if len(parts) > 2 else (parts[0] if len(parts) > 1 else ".")


def write_json(path, data):
    Path(path).parent.mkdir(parents=True, exist_ok=True)
    Path(path).write_text(json.dumps(data, indent=2, ensure_ascii=False), encoding="utf-8")


def read_json(path):
    return json.loads(Path(path).read_text(encoding="utf-8-sig"))
