---
name: pr-summary
description: "Write a CodeRabbit-style walkthrough of the current branch or PR: what changed per file, and risks to check. Use when asked to summarize a PR, branch or diff."
---

# pr-summary

Follow `.ai-review/prompts/summary.md` exactly. Read it now.

- You are running in **claude**: wherever it says `<CLI>`, use `claude`.
- Pass on any arguments the user gave (for example `--base dev`, `--scope src/api`, `--depth deep`).
- Settings (models per tier, size gate, excluded paths) are in `.ai-review/config.json`.

You may use the `Agent` tool for workers instead of `run-workers.py`: model `haiku` for the cheap tier and `sonnet` for the strong tier, each given one chunk file and the worker prompt, saving its JSON to `<run-folder>/out/`.
