<!-- ai-review:start -->
## AI code review (ai-review kit)

Review, fix, summary and audit workflows live in `.ai-review/`. They work the same in Claude Code, Gemini CLI and Codex.

| Command | Instructions |
|---|---|
| `/pr-summary` | `.ai-review/prompts/summary.md` |
| `/pr-review` | `.ai-review/prompts/review.md` |
| `/pr-fix` | `.ai-review/prompts/fix.md` |
| `/codebase-audit` | `.ai-review/prompts/audit.md` |

If the slash command is not available, read the matching file and follow it. Use your own CLI name (`claude`, `gemini` or `codex`) for `--cli`.
<!-- ai-review:end -->
