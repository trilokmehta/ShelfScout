# /codebase-audit: scan the whole repository

Works the same in Claude Code, Gemini CLI and Codex. `<CLI>` is the tool you are running in.

Arguments (optional): `--scope <folder>`, `--depth quick|deep` (default quick), `--changed-since-last` (files changed since the audit that covered them, plus files never audited), `--cross <cli,cli>`.

## Depth

- `quick`: free tools + cheap model on every chunk + strong model on high-risk chunks only. Start here.
- `deep`: strong model on every chunk. Costs several times more. Use on a `--scope`.

## Steps

1. Chunk the repo:
   ```
   python .ai-review/scripts/chunk.py repo [--scope <folder>] [--changed-since-last]
   ```
   It groups files by folder into chunks, marks high-risk ones, and prints the run folder.
   If the run folder from an earlier interrupted audit exists, `run-workers.py` skips chunks that already have output, so re-running resumes.

2. Run the free tools that exist in this project and save their output to `<run-folder>/tools.txt`. Only run what is configured; do not install anything:
   - JS/TS: `npx tsc --noEmit`, `npx eslint .`, `npm audit --omit=dev`
   - Python: `ruff check .`, `mypy .`, `pip-audit`
   - Go: `go vet ./...`; Rust: `cargo clippy`
   Convert real errors from these into findings yourself later (step 5); the workers do not need to repeat them.

3. Run workers:
   ```
   python .ai-review/scripts/run-workers.py <run-folder> --task review --cli <CLI> --tier cheap --focus quick
   python .ai-review/scripts/run-workers.py <run-folder> --task review --cli <CLI> --tier strong --focus deep --only-risky
   ```
   For `--depth deep` run the strong pass without `--only-risky` and skip the cheap pass.

4. Merge:
   ```
   python .ai-review/scripts/merge.py <run-folder> --name audit-<YYYY-MM-DD>
   ```
   The merge also groups the same problem repeated in many places into one finding with a `locations` list.

5. Verify every `critical` and `major` finding at its line, as in `review.md` step 5. Add real errors from `tools.txt` as findings. Re-render with `--render-only`.

6. Report: totals by severity and by top-level folder, the top 10 to fix first, and where the full report is (`.ai-review/results/audit-<date>.md`). Suggest fixing with `/pr-fix --from .ai-review/results/audit-<date>.json --severity critical,major`, one folder per branch so each PR stays small.

7. Record the audit point, with the same scope you audited (omit it for the whole repo):
   `python .ai-review/scripts/merge.py --mark-audited [--scope <folder>]`.
   Each scope is remembered separately, so `--changed-since-last` re-audits changed files and also every file that no audit has covered yet (it prints a NOTE with the count).

## No worker CLI (fallback)

Use this when your tool has no subagents and `run-workers.py` cannot find `claude`, `gemini` or `codex` (for example in an IDE agent such as Antigravity with no CLI installed). Instead of running `run-workers.py`:

1. Read `.ai-review/prompts/review-worker.md` once.
2. For each chunk in `<run-folder>/manifest.json` (risky chunks first), read `<run-folder>/chunks/<id>.txt`, apply the worker rules, and write your JSON to `<run-folder>/out/<id>.review.self-main.json`. Use focus `deep` for risky chunks and `quick` for the rest.
3. Skip chunks whose output file already exists, so an interrupted run can resume.
4. Then continue with the next step as normal.

This is slower and uses your main model, so for a large audit suggest installing a CLI (`gemini` is cheapest) or using `--scope`.
