---
name: pr-fix
description: "Apply findings from a pr-review or codebase-audit report: pick findings, fix file by file, run tests, commit after approval. Use when asked to fix review findings or comments."
---

# pr-fix

Follow `.ai-review/prompts/fix.md` exactly. Read it now.

- You are running in **claude**: wherever it says `<CLI>`, use `claude`.
- Pass on any arguments the user gave (for example `--base dev`, `--scope src/api`, `--depth deep`).
- Settings (models per tier, size gate, excluded paths) are in `.ai-review/config.json`.

You may use the `Agent` tool for workers instead of `run-workers.py`: model `haiku` for the cheap tier and `sonnet` for the strong tier, each given one chunk file and the worker prompt, saving its JSON to `<run-folder>/out/`.
