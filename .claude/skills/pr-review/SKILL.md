---
name: pr-review
description: "Review the current branch or PR like CodeRabbit: cheap and strong model workers per chunk, dedupe, verify every major finding, rank by severity, optionally post PR comments. Use when asked to review a PR, branch or changes."
---

# pr-review

Follow `.ai-review/prompts/review.md` exactly. Read it now.

- You are running in **claude**: wherever it says `<CLI>`, use `claude`.
- Pass on any arguments the user gave (for example `--base dev`, `--scope src/api`, `--depth deep`).
- Settings (models per tier, size gate, excluded paths) are in `.ai-review/config.json`.

You may use the `Agent` tool for workers instead of `run-workers.py`: model `haiku` for the cheap tier and `sonnet` for the strong tier, each given one chunk file and the worker prompt, saving its JSON to `<run-folder>/out/`.
