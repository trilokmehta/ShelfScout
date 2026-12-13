---
name: git-workflow
description: Team Git workflow (main / dev / feature-fix branches, issues, pull requests, review notes, versions, changelog, releases, hotfixes, branch cleanup). Use whenever the user reports a bug, asks for a feature or fix, wants to start work, create an issue or branch, commit, push, open/review/merge a PR, cut a release or version, update the changelog, roll back production, or clean up branches, and before any git push.
---

# Git workflow: main / dev / feature

We code separately, review together, and merge through pull requests. Nobody pushes directly to `main` or `dev`.

## First: check for a skill update (once per session)

This skill is a copy of `skills/git-workflow/SKILL.md` from `trilokmehta/auto-merge-Erpli`. Copies go stale, so the first time this skill is used in a session, check whether a newer version exists. Do this quietly and before anything else:

```bash
gh api repos/trilokmehta/auto-merge-Erpli/contents/skills/git-workflow/SKILL.md -H "Accept: application/vnd.github.raw" > "${TMPDIR:-/tmp}/git-workflow-latest.md"
diff -q "<path of this SKILL.md>" "${TMPDIR:-/tmp}/git-workflow-latest.md"
```

- **Same, or the command fails** (offline, no `gh` login, no access): say nothing and carry on. Never block the task on this check.
- **Different:** tell the user in one short message: "A newer version of the git-workflow skill is available. To update: `git pull` in your auto-merge-Erpli clone (or `git clone https://github.com/trilokmehta/auto-merge-Erpli.git` if you do not have one), then re-run `.\install.ps1` (or `.\install.ps1 -Project <path>` for a project install)." Then continue the task with the rules below.
- Do not overwrite the installed skill yourself, and do not ask again in the same session.

## The three layers

| Branch | Purpose | Who writes to it | Deploys to |
|---|---|---|---|
| `main` | Production-ready, always stable | Only via PR from `dev` (release) or `hotfix/*` | Production |
| `dev` | Integration branch, everything reviewed but not yet released | Only via PR from feature/fix branches | Staging / testing |
| `feature/*`, `fix/*`, `chore/*`, `hotfix/*` | One task each, short-lived | The person doing the task | Nothing |

```
feature/login-page ─┐
fix/cart-total     ─┼─PR─▶ dev ─PR (release)─▶ main
chore/update-deps  ─┘
hotfix/payment-bug ─────────────PR────────────▶ main  (then merge main back into dev)
```

## Rules (always follow these)

1. **Never commit or push directly to `main` or `dev`.** If the current branch is one of them, create a branch first.
2. **Branch from the latest `dev`** (hotfixes branch from `main`).
3. **One task = one branch = one PR.** Keep PRs small and focused.
4. **Every PR needs one review** from a teammate before merging. Do not approve your own PR.
5. **Delete the branch after it is merged** (remote and local). No stale branches.
6. **Never commit secrets.** `.env` is gitignored; share keys through a password manager, not git. Never commit service-role keys.
7. **Never force-push** to `main` or `dev`. On your own feature branch only with `--force-with-lease`, and only if no one else uses it.
8. The build must pass before opening a PR (this repo: `npm run build`; use your product's build command).
9. **Every PR into `dev` updates `CHANGELOG.md`** under `Unreleased`. Exceptions: `main` into `dev` sync PRs, release-prep PRs, and typo-only PRs.
10. Releases are tagged `vMAJOR.MINOR.PATCH` and listed in `CHANGELOG.md`.
11. **A Claude review note must be posted on the PR before it is approved or merged.** Critical or Major findings must be fixed first.
12. **Every change starts as an issue** (typo fixes excepted). Branch, commits and PR all reference it. See "Issues".

## Branch naming

`<type>/<issue-number>-<short-kebab-description>`

- `feature/14-theme-builder-preview`
- `fix/21-checkout-total-rounding`
- `chore/30-upgrade-vite`
- `docs/31-style-guide`
- `hotfix/40-login-crash` (from `main`, urgent production fixes only)

## Daily flow

### 1. Start a task (from an issue)

Find the issue (or create it: `gh issue create`), assign it to yourself, then branch from `dev` using its number:

```bash
git checkout dev
git pull origin dev
git checkout -b feature/14-my-task
```

### 2. Work and commit often

```bash
git add <files>            # prefer naming files over `git add -A`
git commit -m "Add product variant picker (#14)"
```

Commit messages: imperative, present tense, under about 70 characters, ending with the issue number ("Fix cart total (#21)", not "fixed stuff"). Explain the why in the body when it is not obvious.

### 3. Stay up to date (at least daily, and before opening the PR)

```bash
git fetch origin
git rebase origin/dev      # or: git merge origin/dev  (if the branch is shared)
```

Resolve conflicts locally, run `npm run build`, then continue.

If the branch was already pushed and you rebased, update it with `git push --force-with-lease` (a plain `git push` is rejected after a rebase). Only do this on your own branch.

### 4. Push and open a PR into `dev`

```bash
git push -u origin feature/14-my-task
gh pr create --base dev --title "Add my task (#14)" --body-file pr.md
```

Write `pr.md` from `.github/pull_request_template.md` (what changed, why, how to test, checklist, and `Closes #14`). Do **not** use `--fill`: it skips the template. Without the flags, `gh pr create` in a terminal also offers the template interactively.

The PR body **must** contain `Closes #14` so the issue links and closes automatically on merge. Use `Refs #14` if it only solves part of the issue.

PR description should include: what changed, why, how to test, and screenshots for UI changes.

### 5. Review (Claude posts a review note first, then a teammate)

- Claude posts the **review note** (see "Review note" below) on the PR. To get it, ask Claude: *"review PR #n"*.
- Read the diff. Check logic, edge cases, secrets, leftover debug code, and that the build passes.
- Run it locally if it is a UI or behavior change: `gh pr checkout <number>`.
- Approve, or request changes with specific comments.

### 6. Merge and clean up

Use **Squash and merge** for feature/fix/chore PRs into `dev` (one clean commit per task).

**Exception: PRs from `main` into `dev` (syncing after a release or hotfix) and `dev` into `main` (releases) use Merge commit, never squash.** Squashing a sync copies the changes instead of sharing history, and the next release can show phantom conflicts.

After merging a task PR:

```bash
git checkout dev
git pull origin dev
git branch -D feature/14-my-task           # delete local (-D is required: squash merges are not detected by -d)
git push origin --delete feature/14-my-task # delete remote (skip if GitHub auto-deleted it)
git fetch --prune                          # drop stale remote-tracking refs
```

Only run `-D` after the PR shows as merged on GitHub. Check with `gh pr view feature/14-my-task --json state`.

## What goes live (and what stays in dev)

- **Entering `dev` is the first gate.** Merge a feature into `dev` only when it is finished, reviewed and the build passes. Half-done work stays on its feature branch.
- **Releasing is the second gate.** Test `dev` as a whole on staging, then open the `dev` into `main` PR. Everything in `dev` goes live together, so keep `dev` releasable.
- **A feature that is not ready after it reached `dev`:** revert its merge commit in `dev` through a PR, or hide it behind a flag or setting that is off in production. Do not cherry-pick single commits into `main`.
- **Urgent fixes** skip the queue through `hotfix/*` (see below).

## Versions and changelog

Releases use semantic versioning, tagged `vMAJOR.MINOR.PATCH`:

- **MAJOR**: breaking change (for example a database or API change that needs migration work).
- **MINOR**: new features, backwards compatible (`v1.3.0`).
- **PATCH**: bug fixes and hotfixes (`v1.3.1`).

`CHANGELOG.md` is the feature list:

- **Every PR into `dev` adds one line under `## [Unreleased]`** in the right group: Added, Changed, Fixed, Removed, Security. A PR without a changelog line is incomplete. When two PRs conflict on the same lines in `CHANGELOG.md`, keep both lines.
- **At release**, rename `Unreleased` to `## [x.y.z] - YYYY-MM-DD` and add a fresh empty `Unreleased` above it.

### Release checklist (dev into main)

1. Decide the version number from what is in `Unreleased` (any breaking change: major; any feature: minor; only fixes: patch).
2. On a branch from `dev` (`chore/release-x.y.z`): update `CHANGELOG.md` and `package.json`'s `version` (`npm version <major|minor|patch> --no-git-tag-version`), open a PR into `dev`, and merge it.
3. Test `dev` on staging.
4. Open the PR `dev` into `main` titled `Release vX.Y.Z`, with the changelog section as its description: `gh pr create --base main --head dev --title "Release vX.Y.Z" --body-file release.md`. Post the review note, then **merge commit**.
5. Tag and publish:

```bash
git checkout main && git pull origin main
git tag -a vX.Y.Z -m "vX.Y.Z"
git push origin vX.Y.Z
gh release create vX.Y.Z --title "vX.Y.Z" --generate-notes
```
   Paste the matching `CHANGELOG.md` section into the release notes if you want the curated feature list there.
6. Confirm production works, then announce the release.

## Production is broken

**Roll back first, fix second.** Restore service, then find the cause.

1. **Tell the team** you are handling it.
2. **Roll back to the last good version** (fastest option):
   - Redeploy the previous tag/release (`git checkout vX.Y.Z` and deploy), or roll the Cloudflare worker back to its previous version in the Cloudflare dashboard.
   - Or revert the bad release on `main` through a PR: `git revert -m 1 <merge-sha>` on a `hotfix/<issue#>-revert-x` branch.
3. **Then fix properly** with a `hotfix/*` branch from `main` (flow below). Bump the PATCH version (`v1.3.1`) and add it to `CHANGELOG.md` under Fixed.
4. **Reviewer not available?** The repo owner may use the admin bypass to merge the hotfix for a true emergency. Open the PR anyway, label it `priority: critical`, and get it reviewed afterwards. This is the only exception to the review rule.
5. **After the incident:** merge `main` back into `dev` by PR, delete the hotfix branch, and write a short note on what happened and how to prevent it.

## Hotfix (urgent production bug)

```bash
git checkout main && git pull origin main
git checkout -b hotfix/40-short-description   # 40 = issue number
# fix, commit, push
gh pr create --base main --title "Hotfix: ..." --body "Closes #40"
```

After it merges into `main`, tag the PATCH release (see checklist), then **merge `main` back into `dev`** with a PR so the fix is not lost. Delete the hotfix branch.

## Review note (required before approving or merging)

Before any PR is approved or merged, Claude reviews it and posts **one review note as a PR comment**. A human reads the note first, then decides. No note, no merge.

**How Claude reviews**

1. `gh pr view <n>` and `gh pr diff <n>`: read every changed line.
2. `gh pr checks <n>`: CI status. Run `npm run build` locally if the checks are missing.
3. Check the PR is linked to an issue and actually solves what the issue asks. Check for: secrets or `.env` values, broken logic and edge cases, leftover debug code, wrong target branch, missing `CHANGELOG.md` line, unfinished work that should be hidden, and UI changes that were not looked at.
4. Test by running the code where possible, and say clearly what was **not** tested.
5. Post the note: `gh pr comment <n> --body-file review.md`.

**Severity levels** (always say whether it is simple or critical)

| Level | Meaning | Action |
|---|---|---|
| 🔴 Critical | Breaks production or the build, leaks a secret, loses data, or opens a security hole | **Do not merge.** Fix first. |
| 🟠 Major | A real bug or broken behavior in a normal flow, or a broken team rule | **Fix before merging.** |
| 🟡 Minor | Small bug, edge case, or unclear code. Not harmful on its own | Fix now or open a follow-up. Safe to merge. |
| 🔵 Nit | Style, naming, wording | Optional. |

**Verdict** is one of: ✅ **Safe to merge** (no Critical/Major), ⚠️ **Merge after fixes** (Major found), 🛑 **Do not merge** (Critical found).

**Note format** (keep it short, plain words, no jargon where possible):

```markdown
## 🤖 Claude review

**Verdict:** ✅ Safe to merge / ⚠️ Merge after fixes / 🛑 Do not merge
**Risk:** Low / Medium / High, in one sentence why.

### Summary
Two or three sentences: what this PR does and why.

### What changed
| File / area | Change |
|---|---|
| `path/or/area` | one line |

### Issues found
| # | Severity | Where | Problem (plain words) | Fix |
|---|---|---|---|---|
| 1 | 🟠 Major | `file:line` | What is wrong and what would happen | How to fix |

(Write "No issues found" if there are none. Do not invent issues.)

### What I checked
- [x] Build passes (CI / local)
- [x] No secrets in the diff
- [x] Targets the right branch
- [x] CHANGELOG updated
- [x] Linked issue: Closes #n
- [ ] Not tested: <list anything not run or not looked at>
```

The note is a second pair of eyes, not a replacement for a teammate. A human still approves and merges. Post a new note after significant new commits.

## Issues (start every change here)

Issues are how we track work, discuss it, and keep a record of why a change was made.

**Lifecycle:** issue opened, labeled and prioritized, assigned, branch created from it, PR with `Closes #n`, review note, merge, issue closes automatically.

**When to open an issue:** a bug, a feature or improvement, a task or chore, or a question that needs a decision. Skip it only for tiny fixes (typos, wording).

**Use the templates** in `.github/ISSUE_TEMPLATE/`: Bug report, Feature request, Task. Bugs need steps to reproduce and expected vs actual. Features need "Done when" checkboxes.

**Labels**

| Label | Use |
|---|---|
| `bug`, `enhancement`, `chore`, `documentation` | Type |
| `priority: critical` | Production down, data loss or security. Drop everything, use the hotfix flow |
| `priority: high` | Main feature broken or blocks others |
| `priority: medium` / `priority: low` | Normal / when there is time |
| `blocked` | Waiting on something. Say what in a comment |

**Linking keywords** (in the PR description): `Closes #n`, `Fixes #n`, `Resolves #n` close the issue when merged into the default branch (`dev`). `Refs #n` links without closing. Use plain `#n` in commit messages and in `CHANGELOG.md` lines, for example `- Fixed checkout total rounding (#21)`.

**Milestones = versions.** Create a milestone per planned release (`v1.1.0`) and add its issues. At release time, close the milestone. The release notes come from the closed issues and the changelog.

**Closing:** issues close through the PR. For a hotfix PR into `main`, GitHub does not auto-close (the default branch is `dev`), so **always close the issue by hand** after merging (`gh issue close <n>`).

**Useful commands**

```bash
gh issue create                     # new issue (pick a template)
gh issue list --assignee @me        # my open issues
gh issue view 14                    # read one
gh issue edit 14 --add-label "priority: high" --add-assignee @me
gh issue close 14 --comment "Fixed in #15"
```

## Branch cleanup

Run weekly, or whenever the branch list gets long.

```bash
git fetch --prune
git branch -vv | grep ': gone]'    # local branches whose remote was deleted (merged PRs)
gh pr list --state merged --limit 30   # confirm they were merged
git branch -D <name>               # delete one (squash merges need -D, not -d)
git push origin --delete <name>    # delete one remote branch that is still around
```

Recommended repo setting: GitHub, Settings, General, "Automatically delete head branches", so merged PR branches are removed for you.

Never delete `main` or `dev`. Before deleting a branch whose PR is not merged, confirm with its owner. (`git branch --merged` does not list squash-merged branches, so do not rely on it.)

## If something goes wrong

- **Committed to `main` or `dev` by mistake (not pushed):** `git branch feature/rescue` to save the commits, then `git reset --hard origin/<branch>` (this wipes uncommitted work, so commit or stash it first), and continue on the new branch.
- **Pushed to `main` or `dev` by mistake:** stop and tell the team. Fix with a revert PR (`git revert <sha>`), not a force push.
- **Merge conflict:** open the conflicting files, keep the correct code, remove the `<<<<<<<` markers, `git add` the files, then `git rebase --continue` (or commit the merge). Run the build.
- **Wrong branch checked out with uncommitted work:** `git stash`, switch branch, `git stash pop`.
- **Unsure:** ask before running anything destructive (`reset --hard`, `push --force`, `branch -D`).

## One-time repo setup (owner does this on GitHub)

1. Create the `dev` branch from `main` and push it. Set it as the default branch so new PRs target it.
2. Settings, Rules (or Branches), add protection rules for `main` and `dev`. **On a private repo this needs a paid plan (GitHub Pro/Team) or a public repo.** On the free plan, rely on the PR checks workflow, the PR template and this skill instead, and agree as a team never to push to `main`/`dev` directly:
   - Require a pull request before merging
   - Require 1 approval
   - Require status checks to pass (the build/CI job)
   - Require branches to be up to date before merging
   - Do not allow force pushes or deletions
3. Settings, General: enable "Automatically delete head branches"; allow squash merging and merge commits.
4. Add collaborators with Write access, and add a `CODEOWNERS` file if specific people should review specific folders.

## How Claude should behave in this repo

- When the user reports a bug or asks for a feature, offer to create the issue first (`gh issue create`) and use its number in the branch name, commits and PR (`Closes #n`). Ask before creating it.
- Before any commit or push, check `git branch --show-current`. On `main` or `dev`, create a branch first.
- Before a PR is merged or approved, post a review note (format in "Review note") and wait for the human decision. Never merge a PR whose note has a Critical or Major issue open.
- Ask before pushing, opening a PR, merging, or deleting a branch. Never merge a PR without being told to.
- Target PRs at `dev` (or `main` for hotfixes and releases).
- After a PR is merged, offer to run the cleanup commands above.
- Never commit `.env` or any file containing keys.
- When opening a PR into `dev`, add the `CHANGELOG.md` line under `Unreleased`. For releases, follow the release checklist and ask before tagging or publishing.
