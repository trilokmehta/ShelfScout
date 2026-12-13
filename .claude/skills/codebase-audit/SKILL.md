---
name: codebase-audit
description: "Scan the whole repository (or a folder) for bugs, security and quality issues with cheap/strong model workers, then a verified ranked report. Use when asked to audit, scan or find all issues in the codebase."
---

# codebase-audit

Follow `.ai-review/prompts/audit.md` exactly. Read it now.

- You are running in **claude**: wherever it says `<CLI>`, use `claude`.
- Pass on any arguments the user gave (for example `--base dev`, `--scope src/api`, `--depth deep`).
- Settings (models per tier, size gate, excluded paths) are in `.ai-review/config.json`.

You may use the `Agent` tool for workers instead of `run-workers.py`: model `haiku` for the cheap tier and `sonnet` for the strong tier, each given one chunk file and the worker prompt, saving its JSON to `<run-folder>/out/`.
