# /pr-summary: CodeRabbit-style walkthrough

Works the same in Claude Code, Gemini CLI and Codex. `<CLI>` is the tool you are running in: `claude`, `gemini` or `codex`.

Arguments (optional): a PR number such as `12` (then `gh pr checkout <n>` first, with a clean working tree, and use `gh pr view <n> --json baseRefName --jq .baseRefName` as the base), `--base <branch>` (default from `.ai-review/config.json`), `--post` to add the walkthrough as a PR comment.

## Steps

1. Split the change into chunks:
   ```
   python .ai-review/scripts/chunk.py diff --base <base>
   ```
   It prints the run folder and a short table. If it says `NO_CHANGES`, tell the user and stop.

2. If the total is under `small_diff_lines` (the script prints `SMALL`), skip workers: read the diff yourself (`git diff <base>...HEAD`) and go to step 4.

3. Run cheap workers in parallel, one per chunk:
   ```
   python .ai-review/scripts/run-workers.py <run-folder> --task summary --cli <CLI> --tier cheap
   ```
   If your tool has native subagents (Claude Code `Agent` tool), you may instead give each chunk file plus `.ai-review/prompts/summary-worker.md` to a cheap subagent and save its JSON into `<run-folder>/out/`. The result must be the same.

4. Write the walkthrough from the worker outputs (`<run-folder>/out/*.json`):

   ```
   ## Walkthrough
   <3-6 sentences: what this PR does and why>

   ## Changes
   | File(s) | Summary |
   |---|---|

   ## Risks to check
   - ...

   ## Suggested reviewers' focus
   - ...
   ```
   Group related files in one table row. Keep it short.

5. Save it to `<run-folder>/summary.md` and show it. With `--post`, ask the user first, then `gh pr comment --body-file <run-folder>/summary.md`.

## No worker CLI (fallback)

Use this when your tool has no subagents and `run-workers.py` cannot find `claude`, `gemini` or `codex` (for example in an IDE agent such as Antigravity with no CLI installed). Instead of running `run-workers.py`:

1. Read `.ai-review/prompts/summary-worker.md` once.
2. For each chunk in `<run-folder>/manifest.json` (risky chunks first), read `<run-folder>/chunks/<id>.txt`, apply the worker rules, and write your JSON to `<run-folder>/out/<id>.summary.self-main.json`. Use focus `deep` for risky chunks and `quick` for the rest.
3. Skip chunks whose output file already exists, so an interrupted run can resume.
4. Then continue with the next step as normal.

This is slower and uses your main model, so for a large audit suggest installing a CLI (`gemini` is cheapest) or using `--scope`.
