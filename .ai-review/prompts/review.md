# /pr-review: CodeRabbit-style review

Works the same in Claude Code, Gemini CLI and Codex. `<CLI>` is the tool you are running in: `claude`, `gemini` or `codex`.

Arguments (optional): a PR number such as `12`, `--base <branch>`, `--since <sha>` (review only commits after it), `--full` (ignore the last reviewed SHA), `--cross <cli,cli>` (also run other models for a second opinion), `--comment` (post to the PR).

## Steps

0. **If the user gave a PR number `<n>`:** make sure the working tree is clean (`git status --short`; ask first if not), then `gh pr checkout <n>` and use the PR's base branch: `gh pr view <n> --json baseRefName --jq .baseRefName` becomes `--base` below. Use `pr-<n>` as the report name in step 4. With no number, review the current branch and use its branch name (the script makes it filename-safe).

1. Chunk the change:
   ```
   python .ai-review/scripts/chunk.py diff --base <base> [--since <sha>] [--full]
   ```
   Without `--since`/`--full` the script reads the last reviewed SHA from `.ai-review/results/state.json` and reviews only newer commits. If it prints `NO_CHANGES`, stop. Uncommitted and new (untracked) files are included; if it prints `UNCOMMITTED`, tell the user to commit them before step 7 so they are not reviewed twice.

2. Small change (`SMALL` printed): review the diff yourself with the rules in `.ai-review/prompts/review-worker.md`, write the JSON array to `<run-folder>/out/self.json`, and go to step 4.

3. Run workers:
   ```
   python .ai-review/scripts/run-workers.py <run-folder> --task review --cli <CLI> --tier cheap --focus quick
   python .ai-review/scripts/run-workers.py <run-folder> --task review --cli <CLI> --tier strong --focus deep --only-risky
   ```
   `--only-risky` limits the strong pass to chunks marked high-risk. For a second model add e.g. `--cli gemini` runs; the merge counts agreement between models.
   With Claude Code you may use native `Agent` subagents instead (cheap = haiku, strong = sonnet), each given one chunk file plus `review-worker.md`, saving their JSON arrays to `<run-folder>/out/`.

4. Merge:
   ```
   python .ai-review/scripts/merge.py <run-folder> --name pr-<number or branch>
   ```
   This dedupes, ranks and writes `.ai-review/results/pr-<name>.json` and `.md`.

5. Verify (the step that keeps noise out). For EVERY `critical` and `major` finding, and any other finding you are unsure of:
   - open the file at the cited line and read enough around it;
   - keep it only if the problem is real and the trigger in `why` is possible;
   - set `"verified": true` or `false` in the JSON, and fix wrong line numbers.
   Drop nits that only restate formatting a linter would catch. Then re-run `merge.py <run-folder> --name ... --render-only` to refresh the `.md`.

6. Report to the user: counts by severity, then verified findings, most severe first, each as `file:line — summary` with the suggestion.

7. Record the reviewed commit:
   ```
   python .ai-review/scripts/merge.py --mark-reviewed
   ```

8. With `--comment`: ask the user first, then post. Inline comments with `gh api repos/{owner}/{repo}/pulls/<n>/comments` (one per verified finding, `commit_id` = HEAD, `side` = RIGHT), plus one summary comment with `gh pr comment --body-file .ai-review/results/pr-<name>.md`. If GitHub rejects an inline comment (the line is not part of the PR diff), do not retry; list that finding in the summary comment instead. If the repo has a "Claude review note" rule (git-workflow skill), the summary comment satisfies it.

## No worker CLI (fallback)

Use this when your tool has no subagents and `run-workers.py` cannot find `claude`, `gemini` or `codex` (for example in an IDE agent such as Antigravity with no CLI installed). Instead of running `run-workers.py`:

1. Read `.ai-review/prompts/review-worker.md` once.
2. For each chunk in `<run-folder>/manifest.json` (risky chunks first), read `<run-folder>/chunks/<id>.txt`, apply the worker rules, and write your JSON to `<run-folder>/out/<id>.review.self-main.json`. Use focus `deep` for risky chunks and `quick` for the rest.
3. Skip chunks whose output file already exists, so an interrupted run can resume.
4. Then continue with the next step as normal.

This is slower and uses your main model, so for a large audit suggest installing a CLI (`gemini` is cheapest) or using `--scope`.
