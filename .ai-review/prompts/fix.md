# /pr-fix: apply review findings

Works the same in Claude Code, Gemini CLI and Codex.

Arguments (optional): `--from <results file>` (default: the newest `.json` file directly in `.ai-review/results/`, ignoring `state.json`), `--severity critical,major` (default from `auto_fix_severity` in config), `--ids 3,7,9`.

## Steps

1. Load the findings file. Keep findings that match the filter, are not `"status": "fixed"`, and are not `"verified": false`.
2. Show the user the list (`id. file:line [severity] summary`, plus "(+N more places)" when a finding has `locations`) and ask which to fix: all shown, a subset, or none. Wait for the answer.
3. Make sure the working tree is clean (`git status --short`). If not, ask before continuing. If you are on `main` or `dev`, create a branch `fix/review-<date>` first.
4. Fix, grouped by file. A finding with a `locations` list is one problem repeated in several places: fix **every** place in `locations` (each is `file:line`), not only the finding's own `file:line`, and include all those files when you group the work. Only you (the main session) edit files, one file at a time, so nothing conflicts. Read each file around the finding, make the smallest change that fixes it, and do not reformat unrelated code. If a finding turns out to be wrong, skip it and mark it `"status": "rejected"` with a reason.
   With Claude Code you may hand each file to a `sonnet` subagent, one subagent per file, never two on the same file.
5. Run the project's checks: look for test/lint scripts (`package.json` scripts, `pytest`, `go test ./...`, `cargo test`, `Makefile`). Run them. If a fix breaks something, try once to correct it; otherwise revert that fix and mark it `"status": "failed"`.
6. Update the findings file: `"status": "fixed"` on each applied finding.
7. Show `git diff --stat` and a list of what was fixed, skipped and failed. Commit only after the user says yes, message `fix: address review findings (<n> fixed)`.
