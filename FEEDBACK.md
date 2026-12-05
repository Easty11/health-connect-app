# FEEDBACK.md — health-connect-app

Append-only friction log. Captures what's rough about the *workflow* and about
*Claude's behaviour* — not feature bugs (those go to the issue tracker / ROADMAP).

Purpose: surface recurring friction so the loop and the working pattern improve
over time instead of the same papercut recurring silently.

## Convention
- **Append-only.** New entries at the top. Never edit a past entry.
- One entry per friction event. Keep it short: what happened, why it cost time,
  what would prevent it.
- Tag the source: `[workflow]`, `[chat]`, `[code]`, `[ritual]`, `[env]`.

## Format
```
### YYYY-MM-DD — short title  [tag]
**Friction:** what went wrong / what was slow.
**Cost:** what it cost (time, a redo, a wrong commit).
**Fix:** the change that prevents recurrence (or "open" if unresolved).
```

---

### 2026-12-05 — a cloud session's build instructions gave the debug command, and the app broke once Metro stopped  [workflow]
**Friction:** The PR body of GH#90 (Hume node dump, `#57`) and the session's chat gave the operator `npx expo run:android` as the build step. That installs the **debug** variant, which loads its JS from Metro. The operator ran it as given. The dump worked while that PowerShell window held Metro. Once it closed, the app showed "Unable to load script … index.android.bundle" (`loadJSBundleFromAssets`). The 2026-07-11 fix enforces the rule with a PreToolUse hook on Bash/PowerShell commands, which cannot see a command written into a PR body or a chat reply that the operator then runs by hand. A cloud session runs no build at all, so the hook never had a command to block.
**Cost:** A broken app on the scraper device until a release rebuild. During that time the HRV scraper (once its ring is back, GH#85) and the Hume dump would both fail silently.
**Fix:** Any build step written for the operator, in a PR body, brief, closeout or chat reply, is `npm run android` (= `expo run:android --variant release`) and never the bare `expo run:android`. Before sending, the writer greps their own text for `run:android` and `installDebug`. Recovery from a debug install: `npm run android` over the top (release is signed with the same debug keystore, so no uninstall is needed), then the binding check from the entry below.

### 2026-12-04 — after an install-over the HRV service was enabled but not bound; "still ON" did not mean running  [env]
**Friction:** After `npx expo run:android` installed build `bb07864` over the existing app (no uninstall), `adb shell dumpsys accessibility` listed `HRVAccessibilityService` under `Enabled services` but not under `Bound services`; only Microsoft Defender was bound, and `Crashed services` was empty. The Settings toggle read ON, which is all `#52` recorded ("the accessibility service is still ON after the install-over"), so that claim covered the toggle and not the binding. Toggling the HRV service off and on rebound it (both HRV and the new Hume dump service then appeared in the bound list). Surfaced while enabling the Hume dump (health-app design 0017 U9, `#57`).
**Cost:** None this time: the Samsung scraper has no live device behind it (GH#85), so no capture was missed. With the ring back, an unbound service after any rebuild would miss every morning's HRV silently.
**Fix:** After every install-over, check the binding, not the toggle: `adb shell dumpsys accessibility | Select-String -Pattern HRVAccessibilityService` must show the service inside `Bound services:{...}`. If it is enabled but not bound, toggle it off and on in Settings → Accessibility → Installed apps, then recheck. Whether every install-over unbinds it, or only some, is not measured (one observation).

### 2026-10-09 — a code comment asserted library behaviour nobody had read; it steered a wrong hypothesis  [code]
**Friction:** `src/backgroundSync.js` said "`registerTaskAsync` overwrites the existing registration of the same name,
so repeated calls are safe." Diagnosing a 40 h background-sync silence, that sentence read as "re-registering on every
app open may reset the 6 h window" and became the leading suspect. The installed `expo-background-task` /
`expo-task-manager` 56.0.27 sources say otherwise: a repeat call is a no-op (JS early return, `TaskService.registerTask`
updates options only, the scheduler skips cancel-and-replace while its worker is enqueued). The comment was plausible,
unsourced, and wrong in its mechanism while right in its conclusion.
**Cost:** a ruling and a source-read detour to rule out a mechanism that never existed; the real cause (Q25) is still open.
**Fix:** a comment that states what a library does cites where it was read (file and version). Corrected to do so
(`83b9db9`), with a re-verify note for upgrades. Download the exact locked package with `npm pack <name>@<ver>` into
a scratch dir — a remote session has no `node_modules`, but the registry is reachable.

### 2026-10-09 — "Last background sync" shows an absolute locale date; a misread date cost a diagnostic round  [workflow]
**Friction:** the status line renders `new Date(lastBg).toLocaleString()` (`09/10/2026, 9:41:28 pm`). The 05:47 AEST stamp
of 8 Oct was reported as 05:45 on 9 Oct; the server had no event at that time, which produced a contradiction ("a
success stamp with no POST") that was only dissolved by the operator re-reading the date. A bare dd/mm timestamp
carries no age, so staleness is invisible and misreadable at a glance.
**Cost:** one round of reconciling a stamp against rows that could not match; a 40 h background silence looked like a
24 h one until the date was fixed.
**Fix:** show age ("3 h ago", amber past ~13 h), not just the timestamp — in the staleness brief (Q25). Until then,
read the stamp's date before reasoning from its time.
**Resolved 10 Oct 2026:** the line now shows the age (`#51`, merge `845f8c4`), amber past 13 h, with the absolute time secondary.

### 2026-10-09 — prod reads: the laptop cannot reach the DB, and the Railway agent cannot run SQL  [env]
**Friction:** `railway run` from the operator's laptop cannot reach prod Postgres (private hostname; it falls back to a
local SQLite). Railway's MCP agent has no SQL tool. A multi-statement `psql`/Python script was the wrong shape for both.
**Cost:** a script handed over that could not run; one wasted agent call.
**Fix:** for prod reads give **single SQL statements for the Railway query editor, one per run**, or a
`railway ssh --service health-app-backend` + `/opt/venv/bin/python -m scripts.<name>` recipe. The Railway HTTP-log
tool (`get-logs`, `types:["http"]`) is readable from a session and keeps ~7 days — good for "did a POST arrive".

### 2026-10-03 — negative-control counts via `grep -c FAIL` included the summary line  [code]
**Friction:** the first mutation-check pass for `#48` reported "fails 4 / 2 / 2". The sim prints `FAIL` on each
failing check line AND again in its `N FAILURE(S)` summary, so `grep -c FAIL` over-counted every figure by one;
the real counts were 3 / 1 / 1. Caught by recounting on the check-line anchor (`^  FAIL`) before the figures
reached `DECISIONS_LOG`. Third recurrence of counting the word instead of the field (2026-07-20).
**Cost:** one recount; had it landed, `#48`'s How-you-know would have carried wrong control figures.
**Fix:** count the field — anchor on the check line, and before quoting any control figure assert the baseline
reads 0 and every mutant reads ≥ 1. A figure that came from a word-grep is not a figure.

### 2026-10-03 — a remote session cannot read the deployed backend schema; a repo spec doc is not the live contract  [env]
**Friction:** the brief asked for an error "in fetchMeta, top-level"; `docs/health-app-sync-events-spec.md` types
`fetchMeta` as `dict[str, FetchMetaEntry]`, which a bare string would violate. The deployed `/openapi.json` (the
source `gen:contract` reads) is behind the egress proxy (CONNECT 403), so the spec doc could not be checked
against the live server.
**Cost:** a gate-and-ratify round trip instead of a one-step answer; resolved by operator ruling, not by evidence.
**Fix:** for any payload-shape change, treat the repo spec doc as a claim and the deployed schema as the
authority; where the session cannot read it, design to the stricter reading and name the unverified surface in
the decision (`#48` does). Chat or the operator can read `/openapi.json` and settle it.

### 2026-09-24 — CORRECTION to 2026-09-22 "a release APK emits no ReactNativeJS logcat"  [code]
**Friction:** the 2026-09-22 entry's premise is wrong. The operator's 24 Sep logcat (the #44 token-expiry
diagnosis) showed full `ReactNativeJS` output from the release build. The earlier empty read was timing — the
capture window missed the run — not an absence of JS logging. (Operator-read on an unseeable surface; recorded
as reported, not re-observed by Code.)
**Cost:** a false constraint in the store: "release builds cannot log" would steer a future diagnosis away
from logcat, and it hid a real consequence — the full-payload `Syncing data:` dump in `src/api.js` WAS
reaching logcat, writing every synced health record there.
**Fix:** the 2026-09-22 entry is left as written (append-only); this entry supersedes its premise. Its rule —
on-device failures get a payload-visible signal, never a logcat-only one — stands on its own merits
(logcat is still an unseeable, per-device, uncaptured surface). The payload dump is removed (`#47`); the
bounded `[HC payload summary]` line is the only payload log.

### 2026-09-22 — this repo is bare workflow: `app.json` permissions never reach the build  [env]
**Friction:** `android/` is committed and built directly; there is no `expo prebuild` in the build path,
so `app.json` `android.permissions` and plugin config are inert. `#44` added the background permission to
`app.json` only, so the built APK never declared it — the OS showed no background toggle and `#45`'s Enable
button had nothing to grant. Cost two device round-trips to surface the real cause.
**Cost:** two operator rebuild-and-test cycles chasing a permission that was never in the manifest.
**Fix:** manifest edits go in `android/app/src/main/AndroidManifest.xml`; `app.json` is kept in sync only
as the source of truth for the day prebuild is ever run. Recorded in CLAUDE.md § Environment and `#46`.

### 2026-09-22 — global expo-cli is deprecated; `npm run android` is the only supported build path  [env]
**Friction:** the global `expo-cli` is deprecated and dies AFTER a successful release build by trying to
start a dev server, which reads as a build failure when the build actually succeeded.
**Cost:** a false "build failed" read on a build that had already produced the APK.
**Fix:** use `npm run android` (the local Expo CLI) for release builds — it is the only supported build
path here. Never invoke the global `expo`/`expo-cli` for a build.

### 2026-09-22 — a release APK emits no ReactNativeJS logcat; on-device errors must ride the payload  [code]
**Friction:** the Steps 30d deep sync failed deterministically at page 3 (twice, identical `fetch_meta`),
but *why* was unobservable — the release build produces no JS logcat, and the phone/logcat are unseeable
surfaces. The failure could only be split once the error string was carried in the sync payload.
**Cost:** an entire diagnostic cycle spent establishing that the error was on the phone and invisible,
before any fix could target it.
**Fix:** telemetry that stays on the phone is not telemetry. On-device fetch errors are carried in
`fetchMeta` (`error`, `failedDays`, `sliced` — `#41`) so a failure is a server-side query, not a
device-attach session. Default this pattern: any new on-device failure mode gets a payload-visible
signal, never a logcat-only one.

### 2026-09-21 — an artefact commit that satisfies a row's open disposition must update the row  [ritual]
**Friction:** `6ce4273` (2026-08-08) committed `nodedump.txt`, resolving the `feat/hrv-node-dump`
row's explicitly-open "commit/gitignore/delete disposition" — but the row itself was never touched.
It kept reading "nodedump.txt itself remains untracked … disposition is open". Six weeks later a
brief was written against that stale row and treated Part B (commit nodedump.txt) and a privacy
go/no-go as live, when both were already settled on master.
**Cost:** A whole session spent verifying that most of a brief was already done; a near-miss where
the stale row could have driven a redundant commit or a needless privacy escalation.
**Fix:** When a commit satisfies a disposition a store row calls open, close that row in the **same**
commit (or the session's close-out). A row is a claim about master; an artefact landing that changes
the claim and leaves the row is a silent divergence — the repo-is-truth loop only holds if the row
moves with the artefact.

### 2026-09-21 — a shallow remote clone makes merge-base/cherry lie  [env]
**Friction:** The remote session's checkout was a shallow clone (`.git/shallow` present;
`git rev-parse --is-shallow-repository` → `true`). `git merge-base origin/master 7888067` returned
empty and `git cherry` showed every commit `+`, which was read as "unrelated lineage, fix reached
master some other way". After `git fetch --unshallow`: merge-base `8c63856`, `fb3310e` `-` — the fix
was on master by ordinary patch-equivalence all along.
**Cost:** Two store records (`#39`, a `BRANCHES` row) landed with a wrong lineage claim, needing this
repair PR. Also: `git push --delete` of a remote ref is refused **HTTP 403** in the remote session
(egress proxy blocks destructive ref ops), so both branch deletions had to be handed back as operator
steps.
**Fix:** In a remote session, run `git rev-parse --is-shallow-repository` before trusting any
history-spanning read (`merge-base`, `cherry`, `log --all`, ancestry) — `git fetch --unshallow`
first if it says `true`. And plan branch/ref **deletions as operator steps up front**: the remote
session cannot push a delete.

---

### 2026-08-17 — governance that is a code change's rationale lands with that branch  [ritual]
**Friction:** Two standing rules pointed opposite ways. **Governance batching** says at most one
`gov(...)` commit per session, at close-out, never interleaved with feature work. **Number-at-merge**
and the DECISIONS_LOG discipline ("every code-gating decision carries a How-you-know artifact") both
assume a decision entry rides the branch whose code it decides. `#36`'s reasoning was *produced by
the review of that branch*, so batching it to close-out would have put the implementation on master
ahead of its rationale — and had the session ended in between, the branch would have been deleted
and taken the review with it.
**Cost:** None realised — the collision was named and resolved before the land, and the operator
endorsed the resolution. Untreated, the expensive version is silent: a future session follows
batching literally, lands `majorityWriter()` bare, and the "why not `??=`" reasoning dies with the
branch. That is the `Q12` dies-at-merge and `#19` logged-≠-landed hazard in a new costume.
**Fix:** **Governance that is the rationale for code on a branch lands with that branch, as its own
commit — not at close-out.** Batching's purpose is to keep code commits clean and stores from
thrashing, which a single separate `gov(...)` commit on the same branch fully satisfies. Store
*reconciliation* (question closes, ROADMAP, `closeout.md`) still batches to close-out, because it
cites landing SHAs that do not exist until the merge. The test: does this governance edit explain
the diff beside it, or record what happened to the session? The first rides the branch; the second
waits. When two rules collide, resolve toward the reason behind both and **name the bend** rather
than pick one silently.

### 2026-08-17 — a PowerShell read-modify-write silently double-encoded a store  [env]
**Friction:** A one-token substitution in `OPEN_QUESTIONS.md` was done as
`(Get-Content -Raw).Replace(...) | Set-Content -Encoding utf8`. Windows PowerShell 5.1's
`Get-Content` decodes a BOM-less UTF-8 file as the **ANSI codepage**, so every em-dash, `→` and `·`
came into memory as mojibake; `-Encoding utf8` then wrote that mojibake back as valid UTF-8 and
added a BOM. The substitution itself never matched (its search string contained a real `→`), so the
command's *only* effect was to corrupt 166 lines of a canonical store.
**Cost:** None landed — caught immediately by `git diff --stat` reading 189/166 for a
one-line change, and reverted with `git checkout --`. The near-miss is the point: had the diff not
been checked, a governance store would have gone to master with every special character mangled and
a BOM the guard does not inspect.
**Fix:** **Never round-trip a repo file through `Get-Content`/`Set-Content` for an edit.** Use the
`Edit` tool, which is encoding-correct by construction. Where PowerShell must touch file content,
read bytes explicitly (`[System.IO.File]::ReadAllText($p, [Text.Encoding]::UTF8)`). Standing check
that caught this one and should be habitual: **after any scripted edit, `git diff --stat` must match
the edit's expected size** — a one-line change reporting hundreds of touched lines is an encoding
event, not a big edit. Generalises the existing rule about DB scripts (CLAUDE.md: write a Python
file, don't fight inline quoting) from quoting to encoding.

### 2026-07-20 — a convention holds only where it is generated  [ritual]
**Friction:** The stores were swept to the four states twice (#16/#17 propagated the
block, #20 swept `BRANCHES.md` and `OPEN_QUESTIONS.md`), while the ritual that *writes*
those stores kept instructing the superseded `purpose / why-parked / unblocks-on` column
set and `parked` as a status verb. The defect had a source, and every close-out would
have re-emitted it.
**Cost:** None realised — caught before a close-out ran under the swept stores. Untreated
it would have silently reintroduced the dialect on the next run, indefinitely.
**Fix:** When a convention changes, **sweep the generators before the stores.** A store
fixed under a stale generator is fixed until the next run. The test for whether a surface
is a generator: does it *re-emit* the governed text each run, or merely *store* it? Inert
debt is carried; a generator regenerates. Landed as #21.

### 2026-07-20 — a check that agrees with the expected answer is not thereby confirmed  [chat]
**Friction:** Chat's G1 audit returned PASS by comparing two *empty* extractions — the
extraction failed, both sides were zero bytes, and `cmp` duly reported them identical.
Separately, label counts were reported from word-greps three times running (health-app's
21/16/2, this repo's "`PENDING` ×6", and health-app's ritual at "77" lines against an
actual 80). Same family: a measurement substituted for the measurement actually needed.
**Cost:** A false PASS on the repo pair's core invariant, and three scope figures that
had to be re-derived rather than trusted.
**Fix:** Every integrity check asserts its input is **non-empty and plausibly sized**
before the comparison is allowed to mean anything. A verdict that agrees with the
expected answer is the dangerous case, not the reassuring one — it is where a broken
check is least likely to be questioned. Applied throughout #21: the `PENDING`-section
comparison and the health-app fetch both assert non-empty before comparing, and both
report their byte counts so the assertion is visible rather than merely performed.

### 2026-07-20 — propagation is not parity  [ritual]
**Friction:** #16 established the shared loop-rules block in this repo and #17 re-mirrored
it back to health-app, yet this repo's own `OPEN_QUESTIONS.md` and `BRANCHES.md` went on
carrying `PENDING`, `parked` and `retired` — labels the block never sanctioned. The block
was byte-identical the whole time; the stores it governs were not swept.
**Cost:** Two further sessions read and wrote a vocabulary no rule licensed, and a
third (this one) was needed to sweep it.
**Fix:** Copying a rules block does not adopt the rules. Adoption is complete only when
every store the block governs has been swept to it — treat a propagation commit as
unfinished until that sweep runs, and name the stores in the same session.

### 2026-07-20 — a brief's ANCHOR was read as observed state, and wasn't  [chat]
**Friction:** The brief's ANCHOR stated the branch `gov/branches-vocabulary` was "cut from
master" and the tree clean. Neither was true — the branch did not exist locally or on
origin, and `src/healthConnect.js` was modified. Written in the declarative, an ANCHOR
reads as an attestation the author cannot make: chat has not seen the tree. Phase 1 had
the same shape and only survived because that session happened to cut the branch first.
**Cost:** A halted gate and a round trip before any work began. Cheap here; the same
pattern silently passing is the expensive version.
**Fix:** ANCHOR separates required state from how to reach it, and names which failures
are hard stops. Only the repo root is a genuine hard stop; a missing branch is cut, not
halted on. The "clean tree" line reads "clean except known untracked strays." Corollary
already standing: a statement about a surface chat cannot read is an instruction to
verify, never a report of fact.

### 2026-07-20 — barrier-vs-trigger, and which way to fail  [ritual]
**Friction:** `fix/hrv-capture-regression` names a D2 firewall-gap dependency without
settling whether that dependency prevents the work or merely makes it not-yet-worthwhile.
The four-state rules said a trigger is not a blocker, but said nothing about the case
where the evidence does not settle which one you have.
**Cost:** None yet — caught at the gate. Untreated it produces false BLOCKED rows, which
are the costly direction.
**Fix:** Where the evidence does not settle barrier-vs-trigger, take UNSTARTED — the label
that asserts less. The errors are asymmetric: a false BLOCKED tells a future reader not to
try, while a false UNSTARTED just means someone picks the work up and discovers the
dependency. Now in the shared block (#20). Keep the dependency in the row text as context,
never as an assertion that the work is impossible.

### 2026-07-20 — counting the word instead of counting the field  [chat]
**Friction:** The brief reported this repo carrying "`PENDING` ×6". There were four
PENDING rows: the count included the header's "stays PENDING until" and Q4's body text
"Q4 stays PENDING". The same substitution has now produced wrong counts three times
(health-app's 21/16/2, and this).
**Cost:** Small individually — a scope figure wrong by two. Cumulatively it means every
population figure in a brief has to be re-derived rather than trusted.
**Fix:** Count the field, never the word, and check the total against the population
before reporting. The failure is not carelessness but a substitution that feels
equivalent: full-text search for a label looks like counting the label, and it is not —
it counts prose, headers and cross-references too. Recurred twice after being written
down, so the rule is not yet a rule. **Return trip:** health-app `FEEDBACK` §14 already
carries the rule and needs this recurrence appended; it is unreachable from an
HCA-rooted session (see #20, Q8).

### 2026-07-13 — a "scraper broken" brief was really an app-process crash  [workflow]
**Friction:** The brief diagnosed the dead HRV scraper as a selector mismatch (SH
relayout) and scoped a node-dump build to prove it. The device falsified that: SH
unchanged since 2026-06-24, and the already-present `nodedump.txt` showed the scraper
walking every screen and extracting HRV/HR/RR cleanly as recently as 07-12 05:51. The
real cause was a JS render crash — `SyncScreen` read `gate.deepIfConst4`, which
`validateNight` no longer returns — that killed the RN process and, with it, the
co-hosted `HRVAccessibilityService` (framework marked it `Crashed services`). A reboot
rebound the service, masking the bug. Two things generalise: (1) **a scraper
"opens SH, no progression, timeout" symptom can be an app-process crash, not a
selector problem** — check `dumpsys accessibility` `Crashed services` and the crash
buffer before rebuilding the scraper; the a11y service shares the RN PID and dies with
it. (2) **Parked-on-observation needs a liveness check.** `feat/hrv-node-dump` and
`fix/hrv-capture-regression` were both parked on "empirical verification not yet run,"
and that verification could not run because the app was crashing — a park whose unblock
condition is silently unrunnable reads as "waiting" when it is actually "blocked."
**Cost:** A full diagnostic pass chasing selectors before the device evidence redirected
it; the fix itself was a one-line deletion (`e677f9e`).
**Fix:** Before treating a scraper failure as a selector/relayout issue, adjudicate
against the device first: SH `versionName`/`lastUpdateTime`, `dumpsys accessibility`
Crashed-services state, and the crash buffer. Selector re-map is the response only once
progression is confirmed reaching SH's tree. See [[uiautomator-blind-to-scraper-nodes]].

### 2026-07-11 — debug rebuilds keep re-installing a Metro-dependent APK  [workflow]
**Friction:** Every time we rebuild to debug on-device, `npx expo run:android` (and the
`npm run android` script) installed the **debug** variant, which loads its JS bundle from
the Metro dev server. The overnight/on-unlock HRV scraper then silently fails whenever
Metro or the dev machine is down. This recurred repeatedly; verbal "won't happen again"
assurances did nothing because nothing enforced them — and each recurrence re-masqueraded
as a scraper bug (e.g. the morning `106` deploy gap).
**Cost:** Repeated wasted debugging chasing "scraper" failures that were really a
Metro-dependent build; one full misdiagnosis cycle before dex-gating the installed APK.
**Fix (codified, not remembered):** (1) PreToolUse hook `.claude/hooks/block-metro-build.cjs`
(wired in `.claude/settings.json`, matches Bash|PowerShell) BLOCKS any `expo run:android`
/`run-android`/`installDebug`/`assembleDebug`/`adb install …-debug.apk` that lacks
`--variant release`. (2) `npm run android` now = `expo run:android --variant release`
(standalone Hermes-embedded); `npm run android:dev` is the explicit debug/Metro opt-in.
(3) Standing rule: **only standalone release builds go on the scraper device** — after any
scraper rebuild, dex-gate the *installed* APK (source-clean ≠ deployed). See
[[hrv-last-shrv-phantom-node-misresolution]].

### 2026-06-24 — handoff asserted unpushed work that was already synced  [workflow]
**Friction:** The chat-generated CODE HANDOFF directed a `git push --force-with-lease` to publish "the firewall commit + stranded work," but `feat/deep-sleep-confidence` was already 0/0 with origin — nothing to push. The same handoff carried audit branch positions (`f6d94a8`/`82f0b88`) it itself flagged as unverified.
**Cost:** None — the handoff's own "verify what's ahead BEFORE pushing" step caught it before a no-op force-push. But the premise was wrong end to end.
**Fix:** Treat any git state a handoff *asserts* (unpushed commits, branch topology) as a claim to verify against `git log @{u}..HEAD` / `git rev-list --left-right --count`, never as fact to act on. The protocol's "verify before you build on it" + `;raw` state check is what held; keep gating every destructive git op on a fresh state check, not the handoff's description.

### 2026-06-23 — git stash without --include-untracked breaks release build  [workflow]
**Friction:** `git stash` (default) parks tracked modified files but leaves untracked files in place. The HRV payload includes untracked files in Android source dirs (`res/xml/`, `data/`, `hrv/`, `.kt` files). These were picked up by the build system and caused two sequential failures: (1) AAPT resource linking — `accessibility_service_config.xml` referenced `@string/hrv_service_description` from the stashed `strings.xml`; (2) Kotlin compile — `AppDatabase.kt` referenced Room classes whose dependency was in the stashed `build.gradle`. Required manually moving four directories aside and back.
**Cost:** Two failed build attempts + manual directory shuffling to isolate and clear each blocker.
**Fix:** Use `git stash push --include-untracked` when the working tree has untracked source files that could be picked up by the build system. The `--include-untracked` flag parks all untracked files alongside the tracked ones and restores them atomically on `stash pop`.

### 2026-06-22 — correction to the entry below  [ritual]
The entry below ("wrong-repo close-out near-miss") is inaccurate: it claims the repos share the ritual and that the run was caught before execution. Neither is true — /closeout existed only in health-app, and the run completed there as a no-op, noticed afterward. The mechanism fix (ANCHOR self-check) is unaffected. See DECISIONS_LOG #11.

### 2026-06-22 — wrong-repo close-out near-miss  [ritual]
**Friction:** `/closeout` was about to be run from health-app instead of
health-connect-app. Both repos share the same ritual and the commands look identical
in a chat context where the repo root isn't visible.
**Cost:** Caught before execution, but only because the user noticed. A missed catch
would have overwritten health-app's `closeout.md` and ROADMAP sprint block with
health-connect-app state — silent corruption of the wrong repo.
**Fix:** ANCHOR self-check now baked into `/closeout` (Decision #10). Command refuses
and prints the actual root if it isn't `\health-connect-app`.

### 2026-09-21 — block-metro-build.cjs false-positives on git commit messages  [workflow]
**Friction:** The `block-metro-build.cjs` PreToolUse hook greps the WHOLE bash command string for
`expo run:android` (and other debug-build patterns) and exit-2 blocks unless `--variant release` also
appears. A `git commit` whose message body mentioned the build command (`expo run:android`, without an
adjacent `--variant release`) was blocked — the hook cannot tell a commit message from a build
invocation.
**Cost:** One blocked commit; re-issued via `git commit -F <file>` (message in a scratchpad file, so the
command text carries no trigger words).
**Fix / for next time:** When a commit/PR body must mention the debug build command, either write the
message to a file and use `git commit -F`, or include `--variant release` in the quoted command so the
allow-branch (hook line 23) short-circuits. A durable fix would scope the hook to actual build tool
calls (e.g. ignore `git` commands), but that is a hook change, not this workstream's.

<!-- New entries above this line -->
