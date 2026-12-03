# DECISIONS_LOG.md — health-connect-app

Append-only. New decisions at the bottom. **Never edit or delete a past entry.**
A reversal is a *new* entry that names the entry it supersedes.

Numbering is local to this repo (independent of health-app's log).
Each entry: the decision, the reasoning, and — where it matters — **how you know**.

Status tags: `active` · `held` · `superseded-by #N`.

---

### #1 — Repo is the single source of truth; chat proposes, Code commits  ·  active
**Decision:** All volatile project state lives in this repo, not in Claude.ai
project knowledge or chat memory. Only Claude Code and the `@claude` Action
write canonical state. Chat proposes content; the commit is the only sync point.
**Why:** Drift between a repo copy and a project-knowledge copy is the failure
mode this loop exists to kill. One writer, one truth.

### #2 — Samsung Health accessibility scraper is the permanent HRV path  ·  active
**Decision:** Samsung Ring HRV is acquired via the on-device accessibility
scraper, not Health Connect. Health Connect is the bridge for non-Samsung
sources only.
**How you know:** Samsung Ring HRV does not surface through Health Connect —
confirmed on-device. The scraper is architecture, not a stopgap.

### #3 — Deep-sleep confidence flagger (`deepSleepConfidence.js`)  ·  active
**Decision:** A confidence-scored deep-sleep flagger sits alongside
`healthConnect.js`, scoring whether a night's deep-sleep reading is trustworthy
rather than passing raw stage data straight through.
**Why:** Stage data quality varies by source and night; a confidence layer lets
downstream consumers gate on trust instead of assuming all readings are equal.

### #4 — `runDeepConfidence` held back from readiness / Banister wiring  ·  held
**Decision:** `runDeepConfidence` is deliberately NOT wired into readiness or
Banister modelling yet. It runs and can be inspected, but does not feed the
model.
**Why:** Thresholds need a manual review pass via the gate button against real
nights before its output is allowed to move a score. Infer → surface → confirm.
**Unblocks when:** threshold review complete.

### #5 — 31 Health Connect rows backfilled  ·  active
**Decision:** 31 historical Health Connect rows were backfilled and verified
into the event spine.
**Open caveat:** a one-day date-attribution mismatch between Health Connect and
the scraper is suspected to have misfiled some of these (see ROADMAP Q4). Root
cause unconfirmed — entry stands, correction tracked separately.

### #6 — Fork #1 RESOLVED: tiered dual-source HRV with context firewall  ·  active
**Supersedes:** the prior "Fork #1 parked" state (Polar SDK scope undecided).
**Decision:** HRV capture is not either/or. Two source tiers, plus a hard
context firewall:

- **Scraper (Samsung Ring) = passive baseline floor.** Lower-quality signal,
  zero friction, runs nightly. The default.
- **Polar H10 = deliberate high-quality override.** Better signal, captured at
  the cost of friction, used when a clean read is wanted.

Both are legal sources, discriminated downstream by the `source` tag — this is
device-agnosticism working as designed, not a violation of it.

**Context firewall (load-bearing):** every capture is stamped with a context:
`passive_overnight | calibration | session`.
- `passive_overnight`, `calibration` → readiness-eligible (resting HRV).
- `session` → **NOT readiness-eligible.** Session R-R under vagal withdrawal is
  a category error as a readiness input. It is captured for recovery-kinetics
  value only and the contract marks it non-eligible at the source.

**How you know:** session RMSSD ≠ readiness HRV is established
(vagal withdrawal during exercise). The guard cannot live in backend good
intentions; it lives in the context tag stamped by the app at capture time.
**Consequence:** `src/contract/` carries `source` + `context`, and is the
component that makes multi-source / multi-context capture safe.

### #7 — Concern-split commit convention  ·  active
**Decision:** The uncommitted payload lands as concern-scoped commits, split by
feature concern across branches (deep-sleep → PR #1 on `feat/deep-sleep-confidence`;
HRV → `feat/hrv-capture`). Files that mix concerns are split at hunk level
(`git add -p`), never whole-file. Strays from other workstreams are excluded.
**Why:** Concern-scoped history keeps PR #1 reviewable and prevents concern-bleed
(the "each branch builds, no bleed" gate). Whole-file staging of mixed files drags
unrelated changes across the branch boundary.

### #8 — `src/contract/` is shared capture infrastructure  ·  active  ·  clarifies #6
**Decision:** `src/contract/` (generated enum + `gen:contract` in `scripts/`) is
shared, consumed by BOTH the deep-sleep sync path and the HRV firewall. It commits
on PR #1 only because that branch merges first and `feat/hrv-capture` forks after,
inheriting it — NOT because it belongs to deep-sleep.
**How you know:** import-graph check D1/D2. **D2 must be true** — the HRV path must
actually import the source/context enum, or the #6 firewall is unbacked. If D2 is
false: STOP; wire it before HRV lands.
**Consequence:** contract is a shared dependency; future edits ripple to both.

### #9 — Stray-artifact policy  ·  active
**Decision:** `push_to_hevy.py`, `hevy_routine.json` (Hevy strength workstream) and
`checkin_build_brief.md` (planning doc) are not tracked here. Gitignore or relocate;
never stage into a feature commit.
**Why:** they belong to other workstreams; tracking them pollutes companion-app
history and the concern-split.

### #10 — ANCHOR self-check baked into /closeout  ·  active
**Decision:** `/closeout` opens with a hard repo-root check:
`git rev-parse --show-toplevel` must end in `\health-connect-app`. If it does not,
the command aborts unconditionally before writing anything.
**Why:** On 2026-06-22 the ritual was nearly run in the wrong repo (health-app
instead of health-connect-app) — the repos share the same workflow and the commands
look identical in chat. A wrong-repo close-out would have overwritten health-app's
`closeout.md` and regenerated its ROADMAP sprint block with stale health-connect-app
state.
**How you know:** the near-miss happened; this entry is the logged prevention.
**Consequence:** the ANCHOR is the first executable line of `.claude/commands/closeout.md`
and cannot be skipped or deferred.

### #11 — corrects and supersedes #10's justification and details  ·  active  ·  supersedes #10 (rationale only)
**Decision:** The ANCHOR self-check in `/closeout` (the intent of #10) stays. #10's recorded cause, "how you know," and path detail are corrected here; #10 remains in place per append-only.
**Corrections:**
1. FALSE CAUSE. #10 claims the ritual was "nearly run," that the repos "share the same workflow and the commands look identical in chat," and that "the near-miss happened." All false. `/closeout` existed only in health-app; here it returned "unknown command." The wrong-repo run was not a near-miss — it ran to completion in health-app as a benign no-op, noticed afterward by reading its reported commit.
2. BROKEN MECHANISM. #10's check as first written matched `\\health-connect-app$`, which false-aborts on every Windows run (git returns forward slashes). Corrected in the command file to `[/\\]health-connect-app$` (commit 1f8a952).
3. STALE PROSE. #10's body says the root "must end in `\health-connect-app`" (backslash); the working check is the slash-tolerant regex above.
**Why the check still stands:** a ritual ran in an unintended repo with nothing structural to stop it — that fact alone justifies it, not a near-miss.
**How you know:** "unknown command: /closeout" here disproves the shared-command claim; 1f8a952's diff is the mechanism fix.

### #12 — SH 7.x breakage response: tactical re-map; SDK migration not auto-triggered  ·  active
**Decision:** When a Samsung Health UI update breaks the accessibility scraper,
the standing response is a tactical re-map against the accessibility layer. The
Samsung Health Data SDK migration is the structural exit from UI-coupling but is
NOT triggered by a single breakage; it stays roadmap-LATER until a defined trigger
(e.g. Nth breakage in a rolling window, or SDK positive-control passes). The
25 June 2026 re-map embodies that choice.
**What broke (SH 7.00.0.107, One UI 7 / Android 16, verified live on SM-S921B,
25 June 2026):**
1. **Sleep detail → Jetpack Compose.** All sleep data resource-ids gone
   (`sleep_main_scroll_view`, `sleep_stages_chart`, `chart_detail_*`,
   `actual_sleep_time`, `contributor_insight_message_text`). Compose exposes no
   per-element `viewIdResourceName`; sleep values now read from `content-desc`.
2. **Home dashboard redesigned.** `me_recycler_view` / `vitality_score` /
   sleep-timing tile ids gone; energy & sleep are now content-desc cards. Home
   detection moved to `bottom_tab_navigation`; energy nav to a content-desc tap.
3. **Signal relocation, not removal.** HRV (`last_shrv` "Average: 62 ms") and
   sleep HR (`last_shr` "Average: 65 bpm") text ids are INTACT on the Vitality
   screen but render lazily on scroll (and recycle) — so the scraper now
   scroll-accumulates. Respiratory rate moved from the Sleep screen to Vitality
   (`vitality_respiratory_rate_average_title`). Skin-temp is newly available
   (`vitality_skin_chart_layout`), not yet consumed.
**Re-map:** prefer resource-id where it survives (HRV/HR/respiratory on Vitality);
fall back to content-desc string parsing where Compose left no ids (Sleep screen,
home cards). Navigation/detection/scroll re-pointed accordingly. Verified by
parsing the live captured strings — extracted values match SH's on-screen numbers
exactly (HRV 62 ms, HR 65 bpm, RR 13.9 /min; sleep 7h12m / actual 6h23m /
bed 22:12 / wake 05:57; Deep 5m, REM 1h6m, Awake 49m; score 64).
**Known gaps (surfaced, not reconstructed):** Light-sleep minutes and sleep
efficiency are not exposed on the new Compose Sleep screen and are left null —
not inferred. To resolve later (Sleep-stages expandable / factor detail tap).
**Rationale:** stops the bleed without pulling a large migration into a fire, and
prevents single-incident scope creep on the structural path. NOTE: the Compose
migration materially raises UI-coupling fragility and is the kind of event that
should COUNT toward the SDK-migration trigger — flagged, not actioned, here.
**How you know:** live uiautomator dumps from SM-S921B on 25 June 2026 (branch
`fix/scraper-sh-relayout`); parse layer validated against the captured strings
before any code was written into the scraper.
### #13 — health-connect-app master carries the canonical governance stores  ·  active
**Decision:** Governance is per-repo by default (convention locked this session;
the cross-repo statement of it is logged in health-app, not here). This repo's
master is the canonical trunk for the governance stores — CLAUDE.md,
DECISIONS_LOG, FEEDBACK, ROADMAP, OPEN_QUESTIONS, and the `/closeout` command —
which feature branches inherit. The stores were originally bootstrapped on a
feature branch and never merged, leaving master a stub (`CLAUDE.md` =
`@AGENTS.md`, no `DECISIONS_LOG`). This entry ratifies master-as-trunk and
records the one-time, file-scoped transplant. `closeout.md` is deliberately NOT
carried on the trunk — it is session-local handoff state, written per `/closeout`
on the working branch.
**Supersedes:** none.
**How you know:** pre-transplant `git show master:DECISIONS_LOG.md` failed and
master's `CLAUDE.md` was the one-line `@AGENTS.md` stub; stores were taken
file-scoped from `fix/scraper-sh-relayout` onto `chore/governance-bootstrap` and
fast-forwarded into master — a single commit touching store files only, no
feature code (verified by `git diff --stat`).

### #14 — SH scraper sleep-capture gaps resolved  ·  active  ·  supersedes #12 (open-gaps portion only)
**Decision:** The sleep-capture gaps left open by #12 — Light-sleep minutes,
full stage percentages, SpO2 average, and derived sleep efficiency — are
resolved by the SH 7.x re-map landed this session.
**Supersedes:** #12 (open-gaps portion only).

### #15 — OPEN_QUESTIONS.md added to the canonical store hierarchy  ·  active
**Decision:** OPEN_QUESTIONS.md joins this repo's canonical-store hierarchy as
the home for machine-checkable code-state defects and unresolved questions; the
CLAUDE.md stores table is updated to list it.
**Supersedes:** none.

### #16 — HCA governance parity: shared loop-rules block established; #38/#39 discharged, #40 landed  ·  active
**Decision:** HCA adopts the health-app shared loop-rules block verbatim
(BEGIN/END markers), replacing its parallel Single-writer / Canonical-stores /
Decisions-log-discipline / Session-rituals sections and retiring the stale
Session-rituals transplant. This discharges the owed #38/#39 `/closeout` mirror
(body→file sole sink, pointer-only stdout, store-emission retired) and lands
#40's Rules 2–5 (patch-id disposition, terminal-state gate as a new `/closeout`
step, number-at-merge, concern-named branches) plus a `BRANCHES.md` ledger.
Propagation of shared rules is now a verbatim copy from health-app, not a
hand-merge. Twins attribution (grounds health-app #40): the
`claude/session-lifecycle-sleep-dedup-b9k5qf` / `-yg1xx6` twins cited in
health-app #40 were this repo's autonomous session branches, pruned 2 Jul 2026
in the sleep-dedup cleanup — verifiable from HCA history, not health-app's.
Branch disposition: `chore/governance-held-writes` deleted (husk);
`chore/closeout-routing` deleted as superset-superseded (its body→file
substance is now on master; its on-branch "#17" discarded per Rule 4, never a
canon number); `fix/hrv-capture-regression` parked in `BRANCHES.md` (holds the
#8 D2 guard-proof test).
**Supersedes:** the stale in-place Session-rituals transplant;
closeout-routing's provisional "#17".
**How you know:** shared block copied byte-for-byte from health-app `83e0cb2`
l.20–136 (`diff` against source = empty); `/closeout` renumbered, emission step
absent; `git ls-remote` post-session = master + `fix/hrv-capture-regression`
only.

### #17 — Shared block re-mirrored to health-app 504e5e5; #41 local+remote gate landed  ·  active
**Decision:** HCA's shared loop-rules block re-synced verbatim to health-app
master `504e5e5`, carrying #41's terminal-state-gate extension (the gate
enumerates local branches (`git branch`) as well as `refs/remotes/origin` — a
local branch with `+` commits vs `origin/master` must be pushed, parked in
`BRANCHES.md`, or discarded before close). HCA's `/closeout` command step 4
extended lockstep. First application of the edit-in-health-app-copy-to-HCA
mechanism established by #16 — a verbatim copy, not a hand-merge. Local limbo
cleared under the new gate: `feat/deep-sleep-confidence` local deleted (empty
cherry), `fix/scraper-sh-relayout` parked (3 unpushed commits pending review).
**Supersedes:** the #16 shared-block snapshot (remotes-only gate) → now #41's
local+remote gate.
**Note:** "#17" was the provisional number `chore/closeout-routing` tried to
mint on-branch and had discarded (#16 disposition); it is now legitimately
claimed at merge — Rule 4 as intended.
**How you know:** shared block diff vs health-app `504e5e5` l.20–139 = empty;
command step 4 == shared-block bullet verbatim; #NEXT claimed #17 with HCA max
verified `### #16` at the merge instant.

### #18 — F1 writer-identity forwarding: HCA emits flat sourcePackage  ·  active
**Decision:** HCA mappers forward `metadata.dataOrigin` (`react-native-health-connect`
surfaces it as a flat package-name string, not a `{packageName}` object — verified
against a live device `[HC raw]` log, 2 Jul 2026) as the flat `sourcePackage` alias on
every record passed through `safeFetch` in `src/healthConnect.js` (sleep, HRV, heart
rate, steps, workouts). Backend's `get_source_package()` reads the alias first — no
backend change needed. Populates `health_connect_record_sources` with real writers
instead of the `'unknown'` sentinel; dedup behaviour unchanged. Implements the HCA
half of health-app #36/#37.
**Note for the F1 dedup consumer (health-app, pending):** Polar arrives via two
paths — direct AccessLink v4 (health-app #17, authoritative) and `fi.polar.polarflow`
via HC. The dedup pass must prefer direct-API. To be logged to health-app
OPEN_QUESTIONS in a separate session.
**Supersedes:** none.
**How you know:** device log confirms `record.metadata.dataOrigin` is a flat string
(not `.packageName`); code review of every mapper in `src/healthConnect.js` confirms
`sourcePackage` is forwarded on all five record types. **Postgres verification DISCHARGED
2026-08-30** (operator, read-only against `health-app-DB`). The owed residual — non-null
`source_package` in `health_connect_record_sources` after one post-deploy sync — is met:
**zero null `source_package` across all 58,325 rows present**, by record type (rows/nulls)
exercise 82/0, heart_rate 58,013/0, sleep 146/0, steps 84/0. Recency confirmed post-deploy,
`max(synced_at) = 2026-08-30 07:26:44`. (A remote Claude Code session earlier that day could
not run it — Railway's API host is egress-blocked there and the agent proxy is HTTPS-only —
which is why this is an operator run; that attempt note is superseded by this result.)
**Verified for four of the five record types this decision claims.** The table holds exercise
(= workouts), heart_rate, sleep, steps; the fifth, **HRV** (`fetchHRVData` →
`HeartRateVariabilityRmssd`, `src/healthConnect.js:160-167`), has **zero rows** — its mapper
forwards `sourcePackage` identically, but nothing has ever synced through it, because Samsung
Ring HRV flows through the accessibility scraper (the permanent HRV path), not Health Connect.
Tracked as **`Q20`**, open — not closed and not fixed here. This closes the owed check only;
`#18` stays `active`.

### #19 — Energy-score reads select first VALID-BOUNDS node, not `.firstOrNull()` (phantom-duplicate fix)  ·  active  ·  supersedes #12 (value-read portion only)
**Lineage — logged ≠ landed.** This decision was first written 26 Jun 2026 as
`#16` on branch `fix/scraper-sh-relayout` (commit `aab35c4`) and **never landed** —
`git cherry origin/master fix/scraper-sh-relayout` shows its patch-id absent upstream.
Master independently spent #16–#18 in the interim, so the fix is renumbered **#19**
at merge (number-at-merge rule). The code sat correct-but-unmerged for a fortnight
while master kept shipping the phantom read; that gap is the record, not a footnote.
**Decision:** The three Energy-score value reads select the first matching node
with **positive width** (`right > left`), via a new `findByIdValidBounds` helper,
instead of `findById(...).firstOrNull()`. Applies to all three: `last_shrv` (HRV),
`last_shr` (sleep HR), and `vitality_respiratory_rate_average_title` (RR) — a
half-landing that fixed only HRV would leave HR/RR reading phantoms.
**What was wrong:** Samsung Health's Vitality screen renders the factor subtree
**twice** per read — a real on-screen copy and a phantom duplicate left by Compose
view recycling, bearing the *prior* render's value with a degenerate rectangle whose
`right` lands left of `left` (negative width). The phantom sorts first, so
`.firstOrNull()` returned it: the scraper emitted/POSTed the stale copy.
**Discriminator — width, NOT height or importance:** height is unusable (the walk
reads the first Energy-score frame unscrolled, so the real card is below-fold —
`bottom` clamps to screen, `top` past it, giving non-positive height that is NOT
degeneracy); importance is unusable (the RR phantom is `imp=true`). Positive width
(`right > left`) is the sole reliable test.
**Scope:** read-selection only. Parser, navigation, screen detection, scroll, the
Compose Sleep reads, and the POST path are untouched. Three call sites converted.
**Boundary — does NOT fix read-freshness / day-lag.** #19 fixes phantom *selection*.
It does not address the morning day-lag question (whether an earlier `117` was
"yesterday's" value): today's capture proves the valid-bounds node reads on-screen
truth *at capture time*, but the morning-freshness path is verified only by watching
one real morning sync land today's value in Railway post-land. **Day-lag stays OPEN**
— closeout must not mark it resolved on the strength of this entry.
**How you know:** original branch evidence — in-service tree dump (round-3/4 logcat,
`hrv_quarantine/FINDINGS_FINAL.md`) enumerated 2 matches per id with bounds; post-fix
live walk on SM-S921B (26 Jun 2026) read HRV 42 / HR 72 / RR 14.7, each log line
confirming the chosen node had `right>left`. **Re-confirmed 11 Jul 2026** on
`feat/hrv-node-dump`: a read-only node-tree capture (`nodedump.txt`) shows, in one
`WAITING_FOR_ENERGY_SCORE` frame, `last_shrv` phantom `'Average: 106 ms'` at
`Rect(0,4659 - -84,2340)` (width −84) sorting before the real `'Average: 97 ms'` at
`Rect(84,4659 - 996,2340)` (width 912); on-screen value was 97. uiautomator alone
cannot see the phantom (it filters `importantForAccessibility=false`); the service
reads it via `FLAG_INCLUDE_NOT_IMPORTANT_VIEWS`. Backend rows from prior stale POSTs
are not reconciled here (separate concern).

### #20 — Four-state vocabulary adopted; `HANDOFF.md` established in this repo  ·  active
**Decision:** The shared loop-rules block is re-mirrored from health-app `9fa18cc`,
carrying #91's four-state vocabulary (DONE / BLOCKED / OWED / UNSTARTED) as the single
vocabulary for `BRANCHES.md`, `OPEN_QUESTIONS.md`, `ROADMAP.md` and close-outs.
`PENDING`, `parked` and `retired` are struck. `HANDOFF.md` is established here, closing
the interruption-ledger asymmetry #88 left when it scoped that file to health-app only.
The block is additionally amended here with a barrier-vs-trigger tie-break: where the
evidence does not settle whether a dependency is a barrier or a trigger, the row is
UNSTARTED, because a false BLOCKED tells a future reader not to try while a false
UNSTARTED only means someone picks the work up and discovers the dependency.

**G1 knowingly breached.** This session leaves G1 (shared block byte-identical across
repos) breached by our own hand: HCA carries 155/10232/`4243c91ce78e0331ddfa5178aa3006b8`,
health-app `9fa18cc` carries 153/10080/`9436cb223c4b601252152ab4fa6a3547`. The delta is
the barrier/trigger tie-break, added here because this session could not reach health-app
under the single-repo rule. Discharged by re-mirroring HCA→health-app, precedent #17.
Until then **this repo is authoritative for the block.** Recorded here and not only in
`OPEN_QUESTIONS` Q8 because that store is mutable and this one is append-only — the
record must survive Q8 being swept, closed, or renumbered.

**Standing rule for the shared block, either side:** Edit it only from a session that can
reach both repos, or land the edit and its mirror as a paired obligation recorded in an
append-only store before the session closes. An edit made where the mirror is unreachable
guarantees divergence for as long as the return trip is outstanding.

**Why:** A vocabulary holding in one repo and not the other is two dialects wearing one
name — the exact drift #1 exists to kill. `PENDING` was this repo reaching for a state
its sanctioned set could not express. And propagation is not adoption: #16 established
the shared block here and #17 re-mirrored it back, yet this repo's own stores kept labels
the block never sanctioned for two further sessions.

**How you know:**
- Shared block, index content (`git ls-files --eol CLAUDE.md` → `i/lf`, so the gate is on
  LF bytes, not the CRLF worktree): fetched health-app `9fa18cc` block measured
  153 lines / 10080 bytes / md5 `9436cb223c4b601252152ab4fa6a3547`, identical to the
  staged HCA block after splice (`cmp` clean, commit `c6daa92`). Post-amendment
  (`4fa44e6`): 155 / 10232 / `4243c91ce78e0331ddfa5178aa3006b8`, `diff` against source
  showing the two added lines and nothing else.
- Branch enumeration, local **and** remote, run before relabelling rather than trusting
  the existing row set: locals `feat/hrv-node-dump`, `fix/hrv-capture-regression`,
  `gov/branches-vocabulary`, `master`; remotes add
  `claude/hevy-api-workout-query-teulc2`. That last carried no row — the omission
  health-app Q25 records — and now has one. `feat/hrv-node-dump` was local-disk-only and
  was pushed to origin before being rowed.
- Out-of-vocabulary label sweep across both swept stores returns zero:
  `grep -nEi '\b(PENDING|parked|retired|verifying|resolved|open)\b' BRANCHES.md OPEN_QUESTIONS.md`
  → no matches. Status **fields** (not word occurrences) tally 2 BLOCKED / 3 DONE /
  4 OWED / 4 UNSTARTED = 13, reconciling against a population of 5 branch rows + 8
  question rows.
- Q5 was ruled UNSTARTED against the brief's instruction to mark it BLOCKED: its row
  names no blocker in its own content, and the overnight sync is a trigger for when
  reconciliation becomes worth doing, not a barrier to settling the policy.

**Do not revisit unless:** a fifth state is genuinely needed — in which case it is added
to the shared block from a both-repos-reachable session and propagated, never minted in
one repo's store.

### #21 — `/closeout` ritual swept to the four states; the last self-regenerating surface closed  ·  active
**Decision:** `.claude/commands/closeout.md` no longer instructs the superseded
`purpose / why-parked / unblocks-on` column set; it references `CLAUDE.md`'s
State-vocabulary section instead, without restating the states — one definition, one
location. A second form the brief did not anticipate was struck with it: `parked` used as
a *status verb* ("must be pushed, parked in `BRANCHES.md`"), at lines 72 and 74, replaced
with `rowed` — which names the mechanical act without asserting a state, so the ritual can
no longer suggest a label.

The `PENDING` handoff-queue section is **deliberately unchanged**. `PENDING` flags a
transient chat→Code payload — a different object from a branch or question status — and
remains canonical in the stores table. Verified byte-identical across the edit (313 bytes
both sides, non-empty asserted before the comparison was allowed to mean anything).

**The 77-vs-132 divergence is ruled INTENTIONAL as to structure, and NOT ALIGNED as to
vocabulary.** Structure: the two rituals legitimately differ because the repos differ —
health-app's carries a "Recent landings" `CLAUDE.md` block (its step 6) and the #38/#39
copy-back retirement (step 9); HCA's carries the ANCHOR wrong-repo self-check earned by
#10/#11 and the write-a-Python-script DB-query rule earned by this repo's environment.
`CLAUDE.md` permits repo-specific content below the shared block, and none of that content
is vocabulary. Vocabulary: **not aligned** — health-app's
`.claude/commands/closeout.md:34` still reads "must be pushed, **parked** in
`BRANCHES.md`". The #21 brief asserted health-app's ritual was "already struck"; that is
false for this line. Logged as Q11, paired obligation, mirror-first in the next health-app
session; **HCA is authoritative for the ritual's vocabulary in the interim.**

**Why:** #20 swept the stores; the ritual that writes them kept the old dialect, so every
close-out would have re-emitted it. Inert debt is merely carried — a ritual *regenerates*.
This was the only remaining surface of the second kind, which is why it was worth its own
brief. It also refines #91's finding: **over-application is a failure mode alongside
under-application.** Sweeping `PENDING` would have destroyed a live distinction while
claiming to enforce consistency; so would sweeping health-app's line-68 "retired", which
describes a convention being retired, not a branch status. Consistency is enforced on the
*object* the rule governs, never on the *word*.

**How you know:**
- The struck lines, by number, in this repo's copy at 132 lines / 5067 bytes:
  `67` (`purpose / why-parked / unblocks-on` — hyphenated, which is why a `why parked`
  search missed it), `72` and `74` (`parked` as status verb). Post-edit residual grep for
  `why[- ]parked|\bparked\b|unblocks-on|\bretired\b|\bverifying\b`: **zero**.
- `git diff` confined to exactly those three sites (three hunks, `@@ -67 +67,3`,
  `@@ -72 +74`, `@@ -74 +76`); zero changes inside the `PENDING` section (lines 55–61
  byte-identical, both extractions asserted non-empty first); the output template's
  `## PENDING reconciliation` shifted 98→100 by the two inserted lines, content unchanged.
- Shared block untouched by this session and still at 155 lines / 10232 bytes / md5
  `4243c91ce78e0331ddfa5178aa3006b8` — G1 not re-breached.
- health-app's ritual read from `raw.githubusercontent.com` at 80 lines / 5205 bytes
  (the brief said 77 — a third count discrepancy of the same family), non-empty asserted
  before any comparison; `parked` located at its line 34.

**Do not revisit unless:** a further generator of governed text is found — the test is
whether a surface *re-emits* the vocabulary on each run or merely *stores* it. Generators
are swept before stores; a store fixed under a stale generator is fixed only until the
next run.

### #22 — Placeholder guard propagated to HCA; verbatim propagation gains a verify-first precondition  ·  active

**Decision:** three things land together, and the third is the one that outlives the
other two.

1. **The guard is copied, not ported.** `.githooks/pre-push` and
   `scripts/check_governance_placeholders.py` are byte-for-byte copies of health-app at
   `44a4d28` (post-Part-A). Installed per clone with `git config core.hooksPath .githooks`.
   The script is Python and this is a JS/Expo repo — **that cost is real and is being
   stated, not buried**: HCA now carries a Python dev-tooling dependency it did not have.
   It is accepted because a Node port means two implementations of one rule drifting
   apart, which is the exact failure the shared block exists to prevent, rebuilt inside
   the mechanism meant to prevent it. Same machine, same operator, health-app already
   pays the toolchain. Revisit only if HCA is cloned somewhere without Python, and the
   honest fix then is **one** implementation both repos can run — never two.

2. **The shared block is replaced verbatim**, 155 → 215 lines, inside the existing
   `BEGIN/END SHARED LOOP RULES` markers. Not hand-merged, not improved in transit
   (#16/#17). The guard's file list was **verified, not assumed**: HCA has both
   `DECISIONS_LOG.md` and `OPEN_QUESTIONS.md`, so the copied `CHECKS` needs no scoping,
   and the script's `read()` exits **2** on a missing file rather than skipping it — a
   check that cannot run is not a check that passed.

3. **`#16`/`#17` acquire a precondition.** Copy-not-hand-merge kills drift and silently
   assumes the source is the better copy. On 2026-08-04 it was not: HCA's wording of the
   session-open rule was *generic and correct* — "matching the file's actual `###` heading
   format" — where health-app's was pinned to health-app's own grammar and returned **0**
   against HCA's file. A verbatim copy in the direction the rule mandates would have
   **replaced correct wording with the defect, at full fidelity.** The clause now in the
   block's preamble: *verify the source's rule against the destination's actual shape
   before any copy; if the source is wrong, fix it at the source and copy after — never
   fix it in the copy, never hand-merge.* Its first application was its own propagation.

**What the guard actually fixes here, and it is not what the v1 brief claimed.** v1 said
the guard anchors on `^### [0-9]+`. It does not — it matches the literal placeholder token
and computes no max. Three real defects, all cross-repo grammar assumptions:

- **The session-open sweep counted zero in HCA.** `^### [0-9]+` sat in the *session-open
  ritual* bullet, not the guard. HCA heads a decision `### #21 — …`; the sigil defeats the
  pattern. A canon-establishing sweep reporting an empty file as fact. Now `^### #?[0-9]+`.
- **The guard's question arm could never fire in HCA.** `CHECKS` pinned `^## Q#NEXT`;
  health-app heads a question `## Q77.`, HCA heads it `### Q8 — …`. The decision arm was
  already safe in both repos, so **exactly one of two arms was broken** — the shape most
  likely to survive review. Now `^#{2,3} #NEXT` / `^#{2,3} Q#NEXT`: level tolerated, form
  still pinned.
- **The sweep had no question arm at all.** Not a wrong regex — a silence. Anyone
  reporting a Q-max filled the gap *by analogy to the arm that was there*, reaching for a
  health-app-shaped `^## Q`, which counts 0 in HCA. **A missing arm beside a present
  sibling is not neutral; it is a template, and the next reader completes it wrongly.**

**Why:** number-at-merge was enforced by nothing on this side. HCA has never actually
suffered the failure — `git log -S'#NEXT' -- DECISIONS_LOG.md OPEN_QUESTIONS.md` returns
exactly one commit (`46597cb`), and it is prose inside `#17`'s entry, which the guard
correctly does not flag. That makes this prophylactic, and it is worth saying plainly:
health-app earned this guard with a permanent hole at its `#162`; HCA is inheriting the
lesson without having paid for it. Two repos with the same rule and one enforcement is
how the next hole gets dug on the unguarded side.

**How you know:**
- `diff` of `.githooks/pre-push` and `scripts/check_governance_placeholders.py` against
  health-app `44a4d28`: **both empty**.
- `diff` of the two shared blocks post-copy (HCA `CLAUDE.md:8-222` vs health-app
  `CLAUDE.md:20-234`): **empty**. All three `#169` regions present and located: preamble
  clause at `17`, guard bullet at `112`, session-open sweep at `133`.
- **Defect 1 regression control — real, not synthetic, supplied by HCA's own tree:**
  `grep -cE '^### [0-9]+' DECISIONS_LOG.md` → **0**; `grep -cE '^### #?[0-9]+'` → **21**.
  The old rule reported this repo's canonical store as empty.
- **Defect 3 regression control, likewise real:** `^## Q[0-9]+` → **0**;
  `^#{2,3} Q[0-9]+` → **11**.
- **Defect 2 regression control:** against the control commit, `^## Q#NEXT` → **0**,
  `^#{2,3} Q#NEXT` → **1**. The question arm was dead in this repo and is now live.
- **Positive control is SYNTHETIC and the entry says so.** No placeholder has ever reached
  HCA master, so no real case exists to replay. Constructed on a throwaway branch
  (`scratch/guard-control`, `2a3426d`, deleted) carrying both arms in HCA's own grammars —
  `### #NEXT` and `### Q#NEXT`. Pushed to a local bare remote as `master`: **REFUSED**,
  exit 1, with *both* offences named by file and line. A guard verified only against a
  constructed case is weaker evidence and this entry must not read as though it were not.
- **The hook fires — proven by the refusal, not by the passes.** A clean push is
  indistinguishable from an uninstalled hook; that is a false green by a quieter route,
  so the refusal is the load-bearing observation.
- Negative controls, all **exit 0 / ALLOWED**: clean working tree; `--ref master`; clean
  `master` → remote `master`; the placeholder-carrying ref pushed to a *branch*; zero-sha
  branch deletion.

**What arrived with the block that the brief did not name — read this before assuming the
copy was inert.** The block was 60 lines behind, not 3 regions behind, and verbatim copy
brought all of it:
- **A question-state axis** (`OPEN` / `OWED` / `DONE → #N`, under the sole label
  `**State:**`) that displaces the four work-states for `OPEN_QUESTIONS.md`. HCA's
  `OPEN_QUESTIONS.md` preamble and all 11 existing rows still use the four-state
  vocabulary, including `UNSTARTED`, which the new axis does not have. **This copy created
  that divergence.** Logged as its own question below rather than swept here — reformatting
  the store is outside this brief's fence, and #20/#21 established vocabulary sweeps are
  their own concern.
- **The never-render-a-secret rule** (health-app `#111`), which was absent from HCA's block
  entirely. It binds here now.
- The `git config core.hooksPath .githooks` install line beside the `stale`/`land` aliases.

**One inaccuracy carried across deliberately.** The guard script's docstring says "the
alias calls the same script". The installed global `land` alias does **not** — it is
`checkout && merge --ff-only && push && branch -d && push --delete`, with no call to the
guard. The hook is the sole enforcement, and it does cover `land` because `land` pushes.
The claim was not corrected because correcting it here would be fixing the copy in transit,
which #16/#17 forbid and clause 3 above re-forbids. It belongs in a health-app-rooted
session.

**Number claimed at merge.** `origin/master`'s maxima were re-read at the instant of the fast-forward and are quoted here rather than carried from the brief: `git show origin/master:DECISIONS_LOG.md | grep -oE '^### #?[0-9]+'` gives max **`### #21`**; the same sweep over `OPEN_QUESTIONS.md` with `^#{2,3} Q[0-9]+` gives max **`### Q11`**. This branch therefore takes **#22**, **Q12** and **Q13**. The brief's last-verified figures (21 / Q11, 3 Aug) happened to still hold; they were re-read, not assumed.

**Q resolution order at the ff:** two `Q#NEXT` tokens are introduced by this branch. They
resolve **in file order, top to bottom, to the next two integers ascending** — the CI-gap
row first, the question-state-axis row second. Stated here so the resolver is not guessing
against a store whose tail happens to run descending.

**Do not revisit unless:** a third repo joins the project, or a surface pushes to master
without running the hook. The first makes "one implementation both repos can run" a real
question rather than a hypothetical; the second is already tracked below and is the known,
named limit of this work — `core.hooksPath` is per-clone and client-side and cannot bind a
runner, so the `@claude` Action's pushes stay unguarded in HCA exactly as in health-app.

### #23 — The propagated hook landed non-executable; mode is part of the copy  ·  active  ·  rider to #22

**Decision:** `.githooks/pre-push` is tracked **100755**, not 100644. Set with
`git update-index --chmod=+x`, because `core.filemode=false` on this Windows clone means
git will not notice the bit either way and `cp` does not carry it.

**Why it is a defect and not a tidy-up.** `#22` verified the copy with `diff` and got
empty, which is true and insufficient: `diff` compares **content**, and a git hook's
executability is **mode**. Both repos' blobs are the same object —
`8cd10013aa69f4170856c01a7f20b0f265f42039` — while health-app tracked it `100755` and HCA
tracked it `100644`. On a POSIX clone git checks the executable bit and **silently skips a
hook that lacks it**: no error, no output, push succeeds. That is a guard that is
installed, green and blind — the exact failure `#169`/`#22` exist to kill, reproduced
inside the propagation of the fix, one layer below where anyone was looking.

**It did not fire as a false green here**, which is why it survived `#22`'s controls:
Git for Windows treats a file with a shebang as executable regardless of mode, so every
control in `#22` — including the synthetic both-arms refusal — ran a hook that a Linux
clone would have ignored. **A control passing on the only platform that cannot detect the
defect is not evidence about the platforms that can.**

**How you know:**
- `git ls-files -s .githooks/pre-push`: health-app `100755`, HCA `100644` pre-fix, HCA
  `100755` post-fix; blob SHA identical across all three, so the content copy was and
  remains byte-exact.
- `git config core.filemode` → `false` in both clones, which is why neither `git status`
  nor `git diff` would ever have raised it.
- **Scope of the POSIX claim, stated narrowly per the empirical-specificity rule:** the
  mode difference is directly observed; git's skip-if-not-executable behaviour on POSIX is
  documented behaviour and was **not** exercised here — no Linux clone was tested. What is
  attested is the mode, not the skip.

**The generalisation, which is the reason this is a numbered entry and not a chore
commit:** `#22` clause 3 made *verify the source against the destination's shape* a
precondition of verbatim propagation. This adds the dimension that clause did not name —
**verbatim means every attribute git tracks, not merely the bytes.** A copy checked only
by `diff` is checked on one axis. For anything git executes, check `ls-files -s` too.

**Number claimed at merge:** `origin/master`'s max re-read at the fast-forward instant with `^### #?[0-9]+` gives **`### #22`**; this entry takes **#23**.

**Do not revisit unless:** another executable is propagated between repos, in which case
the mode check is part of the copy and not a follow-up to it.

### #24 — `#170`'s CI guard propagated to HCA; the copy's header is repo-specific evidence and cannot be verbatim  ·  active

**Decision:** `.github/workflows/governance-guard.yml` runs the placeholder guard on
`ubuntu-latest`, on `pull_request` targeting master and `push` to master, asserting in order
**(2a)** `.githooks/pre-push` tracked mode `100755`, **(2b)** the hook *executed* as git
executes it against a known-clean ref, **(2c)** the guard against the ref that would land.
Propagated from health-app `#170` — **not authored here**, per the `#169` preamble clause;
parallel authorship would mint the second implementation that clause exists to prevent.
This is HCA's first `.github` directory.

**The executable body is byte-identical. The header is not, and that is the finding.**
Everything from `name: governance-guard` down is a verbatim copy — `diff` against
health-app's copy is **empty**, verified before commit. The header is not, because
health-app's header states **evidence about its own repo**, and four of its claims are false
here:

| health-app's claim | HCA's verified fact |
|---|---|
| "this repo's history has five of them: `e62f89f`, `0aa0200`, `f4b538f`, `cb1b58f`, `9f9437c`" | **one**: `a7cc309`, `Merge pull request #4 from Easty11/chore/governance-held-writes`. Those five SHAs do not exist here. |
| "`Q79` originally attributed this gap to the `@claude` Action" | it was `Q12` here, corrected `18841b7` |
| "branch protection … **IS** set as of 2026-08-05: ruleset `master-pr-gated` (id `20414758`)" | `gh api repos/Easty11/health-connect-app/rules/branches/master` → **`[]`**. No ruleset. |
| `gh api repos/Easty11/health-app/rules/…` | wrong repo path |

The third is the one that matters. **A verbatim copy would have told every future reader
that branch protection is in place here when it is not** — a green check sitting on top of a
false claim of enforcement, which is the exact defect class `#167` → `#169` → `#22` → `#23`
→ `#170` have been chasing, arriving this time inside the propagation of the fix. Adapting
it is **not** improving the copy in transit (`#16`/`#17`); it is `#22` clause 3 applied —
*verify the source against the destination's actual shape before copying, or replicate the
defect at full fidelity.* **The rule is the job; the header is the evidence for it, and
evidence does not propagate.** That distinction is the reusable part: `#16`/`#17` said "copy
verbatim" without ever saying *what a copy is of*, and a file can be simultaneously one
implementation and two repos' evidence.

**`jobs.guard.name` is `placeholder guard (POSIX)` and must stay that string byte-for-byte** —
it is the context a ruleset binds by name, and a required context that never reports reads
as *pending*, not *failed*. Renaming the job would silently unbind a future ruleset.

**Line endings were a real destination check, not a formality.** Both repos set
`core.autocrlf=true`, so the workflow's blob is LF (`122` LF, `0` CRLF) despite being CRLF
on disk. Had HCA differed, every `run:` block would have carried a bare CR into bash on a Linux
runner. Verified on the blob after commit, not on the working copy.

**How you know — four real runs on this repo, and the output quoted is the failing one:**

- **Negative control** — PR `#11`, clean branch, run `31172574034`: **success**, all three arms.
- **Positive, placeholder arm** — PR `#12`, run `31172614745`: **failure at 2c** against the
  merge commit, naming both offences in HCA's own grammars —
  `REFUSED: unresolved governance placeholder in HEAD.` /
  `DECISIONS_LOG.md:571  ### #NEXT — CONTROL ONLY …` /
  `OPEN_QUESTIONS.md:244  ### Q#NEXT — CONTROL ONLY …`
- **Positive, mode arm** — PR `#13`, hook at `100644`, run `31172624557`: **failure at 2a** —
  `tracked mode: 100644  (100644 8cd1001… .githooks/pre-push)`, with the `#23` remediation in
  the error. `#23` reproduced deliberately on a surface that can see it.
- **Positive, execution arm** — PR `#14`, run `31172640907`. Minted for `#170`'s reason and it
  held here too: **2a fires first and short-circuits, so the mode control never runs 2b.**
  With 2a stripped and the hook still `100644`, 2b failed on its own —
  `./.githooks/pre-push: Permission denied`, **exit 126**. Without this the execution arm
  would be argued, not shown.
- All three control PRs closed and their branches deleted, local and remote; `git branch` and
  `git ls-remote --heads origin` both clean at close.

**What this does NOT close, stated because the brief's phrasing was "closes `Q12`".** It does
not. `push: [master]` fires **after** the ref has moved — against the merge button that is
**detection, not prevention**. Prevention needs the `pull_request` arm *plus* a ruleset
requiring the check, and **HCA has no ruleset**: `rules/branches/master` is `[]`. That is
GitHub-side repo config, not committable, **owner Luke**. So `Q12` moves to **OWED** — the
fork is decided and the versioned half is landed — and not to `DONE`, which would assert
nothing further is required by anyone. Marking it `DONE` here would be `#170`'s own
prevention-vs-detection warning ignored one repo later.

**The enforcement now spans three layers here and only one is versioned:** `core.hooksPath`
per clone, the ruleset per repo, this file. Two of the three are absent in HCA today.

**Number claimed at merge:** `origin/master`'s maxima re-read at the fast-forward instant — `^### #?[0-9]+` gives **`### #23`**, `^#{2,3} Q[0-9]+` gives **`### Q13`**. This entry takes **#24**; no new question is minted, `Q12` is reused.

**Do not revisit unless:** the ruleset lands (at which point `Q12` closes and the header's
"NOT set" paragraph becomes false and must be corrected — it is dated for exactly that
reason); the job name changes; or health-app's executable body changes, in which case the
body is re-copied verbatim and the header is re-checked against this repo, not carried.

### #25 — A bare CR in `#24`'s prose silently flipped the whole store to CRLF  ·  active  ·  repair to #24

**Decision:** `DECISIONS_LOG.md` is renormalised to an LF blob, and the one byte that caused
the flip — a bare carriage return inside `#24`'s prose, where the words "a bare CR" were
intended — is replaced by those words. Nothing else in `#24` changes.

**Mechanism, which is the reason this is a numbered entry.** `core.autocrlf=true` normalises
CRLF to LF on `git add` **only for content git classifies as text**, and git's auto
detection treats a carriage return **not followed by a line feed** as a binary marker. One
stray byte therefore switched the whole file to "binary", normalisation was skipped, and
`6a86376` committed all 650 lines as CRLF where every previous commit had stored LF. The
visible symptom was a **three-line edit appearing as a 1217-line diff** — and it would have
recurred on every subsequent commit, permanently, because the CRLF blob is now the baseline
the next diff is taken against.

**Every guard in this repo was green throughout.** The placeholder guard reads decoded text
and is indifferent to line endings; CI's 2a/2b/2c passed; the pre-push hook passed. The
defect is one layer below everything built to watch this store. **`#23` said verbatim means
every attribute git tracks, not merely the bytes — this is the converse: the bytes can be
right in meaning and wrong in encoding, and nothing here was looking at encoding at all.**
It was caught only because the `git merge --ff-only` diffstat was read rather than skimmed.

**Why this is a repair and not an edit to a locked entry.** The append-only rule protects the
*record* — what was decided and why. What changed in `#24` is a control character that was
never intended to be there and that no reader could see, plus the file's line-ending
encoding, which is not part of the record. The change is named here byte-for-byte precisely
so the history still shows it: `#24` is otherwise untouched, and its claims are unaltered.

**How you know:**
- Before `6a86376`, at `18841b7`: `git show 18841b7:DECISIONS_LOG.md` → **CRLF 0, LF 569**.
  After: **CRLF 650, LF 650**.
- Scope was checked, not assumed: of the seven tracked governance and CI files, only
  `DECISIONS_LOG.md` flipped — `OPEN_QUESTIONS.md`, `BRANCHES.md`, `CLAUDE.md`, `ROADMAP.md`,
  `FEEDBACK.md` and `.github/workflows/governance-guard.yml` were all LF and stayed LF.
- Cause located at byte `43578`, a single carriage return with no line feed after it;
  `b.replace(CRLF, b'').count(CR)` → **1** before, **0** after.
- With that byte gone the staged blob normalises again with no config change: **CRLF 0,
  LF 650**. The repair is the removal, not a setting.

**The deterministic fix is a `.gitattributes`, and it is deliberately not in this commit.**
`* text=auto` or `*.md text eol=lf` would make normalisation a declared property of the repo
rather than a heuristic that one byte can flip. That touches every file in an Expo repo and
belongs in its own change with its own controls, not smuggled into a repair.

**Number claimed at merge:** `origin/master`'s max re-read at the fast-forward instant with `^### #?[0-9]+` gives **`### #24`**; this entry takes **#25**.

**Do not revisit unless:** a `.gitattributes` lands, which makes this class impossible rather
than merely fixed; or a store flips again, in which case check for a bare CR **first** — the
diffstat is the tell, and it is visible in the `--ff-only` output of every merge.

### #26 — Shared block re-mirrored; G1 was breached the other way and every store said otherwise  ·  active

**Decision:** HCA's shared loop-rules block is replaced whole with health-app's at `73d5cb8`.
`215 / 15132 / 592d95c82b48361c73ad3b65677de529` → `259 / 18717 /
552728ade81e90edcbc8f12bbbc02a80` (LF form, both sides), `cmp` silent and `diff` empty after.
Both extractions were asserted non-empty and >100 lines **before** either comparison was
allowed to mean anything.

**What was breached, and in which direction.** `#21` discharged G1 at
`4243c91ce78e0331ddfa5178aa3006b8` / 155 lines / 10232 B, with HCA *ahead*. `#22` then took
HCA to 215 by copying health-app. health-app's 2026-08-05 session amended the block five
times with no return trip, putting **health-app** ahead at 259 against HCA's 215 — parity
inverted from the direction the last two entries were written to guard.

**Nothing detected it, and the reason is the entry.** `ROADMAP.md:120` and `closeout.md:101`
both continued to read *"G1 — verified, still discharged."* That sentence was **true when
written and became false without changing**, because a parity discharge was recorded as a
**standing state** rather than as a measurement carrying a date and a hash. There was no
surface holding the fingerprint the claim was taken at, so no surface could contradict it.

> **The rule this earns: a store may record "discharged at `<md5>`" and never "discharged."**

Same defect family as `#24`'s header — a true statement about one instant, carried forward as
a fact about now — and the same family as `Q12`'s original misattribution. Third appearance in
four entries, which is the argument for writing it as a rule rather than a lesson.

**Five amendments land in one edit:** the boundary criterion, number-at-merge's window, the
PowerShell-quoting rule, the `land`-is-no-longer-global ruling, and `#182`'s corrected writer
claim.

**Nothing HCA-only was lost, and that was checked rather than assumed** — the check is the
point, because a whole-block mirror is a silent deletion of anything the source lacks.
Exactly four lines were HCA-only, all four deliberately replaced upstream: the writer claim
(replaced by `#182`), two number-at-merge lines (replaced by the motion-neutral restatement),
and the `--global alias.land` `--ff-only` body (replaced by the `land` ruling — which is why
that ruling is the next entry and the same session).

The staged diff was **48 insertions / 4 deletions**: proportional, and the four deletions are
exactly the four predicted. A whole-file diffstat here would have meant `#25` recurring.

**The mirror is vocabulary-neutral, verified not assumed.** `Q11` gave HCA interim authority
over the struck vocabulary, so a mirror could in principle have re-imported `parked`. It
could not: the word sits at block-relative line 157 in HCA and 179 in health-app, **identical
text**, and no other struck term (`why parked`, `unblocks-on`, `RESOLVED`, `verifying`)
appears anywhere in the incoming block. The mirror neither imports nor removes it. It is now
the **last surviving site of the struck word in either repo** — rowed as the mirror of
health-app `Q33`, and deliberately **not** struck here: editing the block re-breaches the
obligation this entry just discharged, and it needs its own brief with a mirror-first plan and
a G1 re-fingerprint on both sides. Same reasoning that kept `.gitattributes` out of `#25`.

**Four stale rows repaired, none closed on the brief's authority.** Each was read from
health-app `origin/master` from here first: `Q8` item 1 (`Q25` reads `**State:** DONE → #91`,
with a `#93` addendum closing both limbs), `Q8` item 2 (FEEDBACK §14's fifth occurrence
appended at `c7cffa5`), `Q11` items 1 and 2 (`parked` grep over
`.claude/commands/closeout.md` returns **empty**; `BRANCHES.md`'s header now reads the
four-state form at line 8, not the line 3 the row recorded). `Q8` and `Q11` both close.

**A count in the brief did not survive the tree, and it is logged rather than smoothed over.**
The brief gave health-app's block as `259 / 18757`. The tree gives `259 / 18717` — line count
right, byte count 40 out — measured from the blob at `origin/master` with the worktree
verified identical to it. HCA's triple in the same brief matched exactly. This is health-app
FEEDBACK §14's family (a number asserted rather than measured) and belongs in §14's recurrence
log on the return trip; it is recorded here because this is the session that measured it.

**Also checked, and it clears.** §14 occurrence 5 rests on health-app's
`.claude/commands/closeout.md` being **80 lines** where a brief said 77. From this HCA-rooted
session the file's whole history was counted: `08cc0b4` (2026-07-20) is **80 lines / 5205 B**,
matching `#21`'s recorded 5205 byte-for-byte, and the 77 belongs to `35b4110` (2026-07-04).
**Occurrence 5 is not itself a miscount** — 77 was stale, 80 was current. No return trip is
owed on that account. The amendment requesting this check aimed it at *HCA's* closeout.md,
which has never been 80: it was 132 at `#21` and is 134 now. The 80 was always health-app's.

**Numbers claimed at merge:** `origin/master`’s maxima re-read at the fast-forward instant — `^### #?[0-9]+` gives **`### #25`**, `^#{2,3} Q[0-9]+` gives **`### Q13`**, branch 0 behind. This branch takes **#26** and **#27** in file order, and **Q14**.

**Do not revisit unless:** either repo amends the block, at which point the other has a return
trip and the fingerprint in `ROADMAP.md` is the thing to compare against — not the word
"discharged".

### #27 — `land` is repo-local here too; the global ff-only body was a prerequisite of the ruleset, not a detail  ·  active

**Decision:** HCA sets `git config --local alias.land '!gh pr merge --merge --delete-branch'`.
The machine-global `alias.land` stays absent; `stale` stays global and unchanged. HCA's
fresh-clone setup — `core.hooksPath .githooks` plus the local alias, two commands, neither
cloned with the repo — is documented below `END SHARED LOOP RULES`, matching health-app's.

**The ordering is the finding.** Until now HCA's shared block instructed
`git config --global alias.land` with an `--ff-only … git push origin master` body: a
**direct-push** motion, on an alias shared machine-wide with health-app. The ruleset Brief C
sets refuses exactly that push. Setting the ruleset first would therefore have **broken the
landing motion this repo documents, in both repos, at the instant it was set** — and the
break would have presented as a permission error on an unrelated branch, not as a governance
decision. The two were sitting on an outstanding list as independent items. They are ordered,
and nothing recorded that they were. `Q12`'s *"requires that ruleset and nothing else"* is
amended accordingly: it named one prerequisite and missed the one that had to come first.

**Verified with the discriminating form, because the bare form is not a control (`#103`).**
`git config --local --get alias.land` returns the new body; `git config --global --get
alias.land` exits 1 (absent); the bare `git config --get` returns the same value but cannot
distinguish a local value from a stale global one, so it is reported alongside and never
relied on. health-app's own local alias was re-verified intact and identical.

**The global was already unset.** Brief A had done it, so this session's `--global --unset`
would have been a no-op that errors — checked before running rather than run and rationalised.
Had health-app lacked a local override at that moment, unsetting the global would have left it
with no `land` at all.

**The body carries no embedded double quotes**, per the PowerShell-quoting rule this same
session's mirror imported. `--merge`, never `--squash` or `--rebase` (both rewrite the commits
`BRANCHES.md` rows record as landing SHAs); never `--auto` (queues a merge instant you do not
hold, which cannot satisfy number-at-merge); never `--admin`.

**What this does not do:** it does not gate anything. HCA still has no ruleset —
`gh api repos/Easty11/health-connect-app/rules/branches/master` returns `[]` — so
`git push origin master` still succeeds and the PR arm still reports rather than blocks. The
alias is now *shaped* for a gate that does not exist yet. `Q12` stays **OWED**.

**Do not revisit unless:** the ruleset lands, which closes `Q12` and makes the alias
load-bearing rather than anticipatory; or a third repo joins, at which point "one global body
cannot hold two repos' motions" becomes three and the per-clone setup block is the thing to
copy.

### #28 — `Q12` closes on three verified layers, not on the ruleset alone  ·  active

**Decision:** `Q12` moves to `DONE → #NEXT`. Ruleset `master-pr-gated` (id `20573455`) was
created by the operator on 2026-08-08 — `enforcement: active`, `bypass_actors: []`, rules
`pull_request` / `required_status_checks` / `non_fast_forward`, required context read back as
exactly `'placeholder guard (POSIX)'`, `strict: true`. With the pre-push hook (`#22`) and the CI
workflow (`#24`) already in the tree, all three enforcement layers exist in this repo for the
first time, and health-app and HCA are symmetric in enforcement for the first time.

**It does not close on "the ruleset and nothing else."** `#27` already amended that wording once,
for missing the alias prerequisite that had to come first. Closing on it again would repeat the
error the amendment exists to record. The row now carries a three-layer table naming what each
layer covers **and what it does not** — the hook cannot bind a runner or a merge button; the
workflow prevents nothing on its own; the ruleset cannot protect itself, because one deleted
ruleset or one added bypass actor removes enforcement silently and leaves every run green. **Two
of the three layers still have no diff.** That residue is what the row closes *with*, not despite.

**The context string is the part that had to be checked.** It binds by exact match against
`jobs.guard.name`. A required context that never reports reads as **pending**, not failed — so a
typo yields a gate that blocks everything permanently rather than one that blocks nothing, and
from the PR page neither looks like a misconfiguration. Read back from the API rather than
assumed.

**Verified on real content, and each layer refused in turn.** `#24`'s controls were synthetic by
necessity; this is the first non-control land under the ruleset, so the sequence is the evidence:

1. **Hook layer — refused before bytes left the machine.** With this branch's `### #NEXT` still
   unresolved, `git push origin master`:

       REFUSED: unresolved governance placeholder in 2c810f5639b5c51dbac8f0fef6670df60cc7e455.

         DECISIONS_LOG.md:823  ### #NEXT — `Q12` closes on three verified layers, not on the ruleset alone  ·  active

       error: failed to push some refs to 'https://github.com/Easty11/health-connect-app.git'

   **No `Enumerating objects` line anywhere in the output** — the pre-push hook aborted the push
   before any object transfer began. That absence is the load-bearing observation: it
   distinguishes a client-side refusal from a server-side one, and it is why the hook remains
   worth having under a ruleset that would also have refused.

2. **Ruleset layer — refused after the placeholder was resolved.** `git push origin master` with
   a clean tree:

       remote: error: GH013: Repository rule violations found for refs/heads/master.
       remote: - Changes must be made through a pull request.
       remote: - Required status check "placeholder guard (POSIX)" is expected.
        ! [remote rejected] gov/close-q12 -> master (push declined due to repository rule violations)

   `GH013` is the server refusing a motion the hook had no reason to block. **It cites the required
   context by exact string**, which is stronger evidence than the API read-back alone: the gate is
   not merely configured, it is actively being consulted and is resolving the name. Before 2026-08-08
   this push succeeded; four of them did, in the session that landed `#22` through `#27`.

3. **PR path — permitted, once the required check reported green.**

**This is also the retroactive justification for `#27`'s ordering.** `#27` recorded that the
alias had to become PR-shaped *before* the ruleset, and that nothing had recorded the two as
ordered. Step 2 above is that claim under test: the direct-push motion this repo documented until
`#27` is now refused by the server. Had the ruleset landed first, every land in the `#22`–`#27`
session would have failed on `GH013`, and the failure would have presented as a permissions error
on an unrelated branch rather than as a governance decision.

**Also rowed here, one concern in two commits.** `BRANCHES.md` gains rows for the control
branches this row's evidence cites — `scratch/gov-control-{placeholder,mode,exec}` from `#24` and
`control/ruleset-merge-gate` from the operator's merge-gate proof. All four were terminal
(merged-or-discarded and deleted), which the gate permits without a row; they are rowed anyway
because **a control branch's whole value is the evidence it produced**, and a deleted branch with
no row leaves the run IDs in a decision entry pointing at refs nobody can account for. The gate
asks whether a branch is in limbo; it does not ask whether the record survives.

**Number claimed at merge:** `origin/master`'s maxima re-read immediately before the merge — `^### #?[0-9]+` gives **`### #27`**, `^#{2,3} Q[0-9]+` gives **`### Q14`**, branch 0 behind. This entry takes **#28**; no new question is minted, `Q12` is closed against it.

**Do not revisit unless:** the ruleset is deleted or gains a `bypass_actor`, either of which is
invisible to `git diff` and leaves the runs green — the check is
`gh api repos/Easty11/health-connect-app/rules/branches/master` returning non-empty, and
`bypass_actors` staying `[]`. `Q14` and `Q13` are untouched by this and remain open.

### #29 — HCA was running a claim health-app retracted four days earlier  ·  active

**Decision:** `scripts/check_governance_placeholders.py` is brought to health-app's repaired form
where the rule is shared, and repaired independently where it is not. The executable `read()` is
mirrored byte-for-byte (md5 `154e1871fab988fda9ce72170db4071f` — source lines joined with `\n`
plus one trailing `\n`, on the LF blob): it captures raw bytes and decodes UTF-8 explicitly, so a
`UnicodeDecodeError` cannot die inside a subprocess reader thread while git's returncode stays 0,
and it routes non-UTF-8 and empty stores to exit 2. The module docstring is rewritten as HCA's own.

**Why the split — `#22` clause 3, in a new place.** The executable body is the rule and is
mirrored; the module docstring is evidence and is repo-local. Same clause that governed
`governance-guard.yml`'s header at `#24`. `read()` is now identical across the two repos; the
docstrings are deliberately not, and each states only its own repo's surfaces.

**What drifted, and why nothing caught it.** The checker was copied once (`#22`) and both copies
then moved independently. health-app struck the sentence *"…and the alias calls the same script"*
on 2026-08-04 after verifying the alias body never called the script; HCA kept it, running a
retracted claim as live documentation. Separately, health-app's copy carried two claims about HCA's
enforcement state, both false by `#24`/`20573455`, struck at health-app `#184`. The shared block is
parity-governed by G1; `governance-guard.yml` was mirrored byte-identically at `#24`; this script
was under neither mechanism, so both copies drifted and nothing watched. The register question
minted this session (`Q15`) is where that gap now lives.

**Not mirrored:** `main()`'s advisory string — HCA's `"before the fast-forward"` vs health-app's
motion-neutral `"before it lands"`. That wording is a health-app decision; reconciling it here
would be undeclared parity in the other direction. Left divergent and named in the register.

**How you know:** docstring-stripped bodies extracted with `ast` (docstring dropped through
`body[0].end_lineno`), each >50 lines; pre-mirror they differed by **exactly two hunks** — `read()`
and the `main()` string — confirmed by `diff`. Post-mirror `read()` md5 matches health-app's
`154e1871…`; the four exit-code controls were re-run on Windows/`C:\Python314` (clean 0,
placeholder 1 naming file:line, non-UTF-8 2 no traceback, empty 2), plus the `--ref` git-show path
exercised for the non-UTF-8 case where the original thread-decode bug lived.

**Number claimed at merge:** `origin/master` re-read immediately before the PR — decision max `### #28`, question max `Q14`, 0 behind. This entry takes **#29**.

**Do not revisit unless:** the two copies' `read()` diverge again (the register question's job to
prevent), or health-app repairs `main()`'s wording and a return trip is owed.

### #30 — `land` refuses from master now, but the exit-0 no-op it was minted against does not reproduce  ·  active

**Decision:** HCA's local `land` alias gains a `case` guard that refuses from `master`/`main`
before calling `gh`: `!f() { b=$(git branch --show-current); case $b in master|main) echo land:
refusing, not on a work branch; exit 1;; esac; gh pr merge --merge --delete-branch; }; f`. The
documented fresh-clone setup (`CLAUDE.md`) is updated to match. No embedded double quotes
(PowerShell re-quoting rule).

**The premise did not reproduce.** As carried from the `#28` session and this brief, `land` from
`master` runs `gh pr merge` against a branch that is not ours, finds no PR, and **exits 0** — a
no-op reading as success at exactly the moment it is most likely to be run in error (right after a
merge, branch already gone). Under **gh 2.93.0** it does not: `gh pr merge` with no PR returns
**exit 1** (`no pull requests found`), from `master` and from a no-PR work branch alike. The
exit-0 silent-success defect **does not reproduce here** — itself a statement true at one instant
(an earlier `gh`, or a misobservation) carried forward as a fact about now, the same family as
`#24`'s header, `#25`'s CRLF, `#26`'s stale figure, and health-app `#183`'s exit-0 read.

**Adopted anyway, and honestly partial.** The guard still earns its place: `land` from `master`
now refuses *deterministically and legibly* (`land: refusing, not on a work branch`, exit 1)
instead of leaning on `gh`'s version-dependent exit code and oblique message — it is
version-independent where the bare alias was not. It is **partial**: it guards only `master`/`main`,
not the general no-PR-on-a-work-branch case, which still falls through to `gh` (exit 1 today, but a
future `gh` returning 0 would resurface the no-op on a work branch).

**Paired defect, not reached into.** health-app's alias body is identical, so the same guard
applies there; but `land` is repo-local config, not shared-block content, so it is not edited from
here. The pairing is rowed as a question in this store and noted for health-app's next session.

**How you know:** three controls on gh 2.93.0 — from `master`: `land: refusing…`, exit 1; from a
no-PR work branch: `no pull requests found`, exit 1 (not 0); the bare old-alias body from `master`
also exit 1. The permit-from-a-branch-with-an-open-PR control is the real land of this session's PR.

**Number claimed at merge:** `origin/master` re-read immediately before the PR — decision max `### #28`, question max `Q14`, 0 behind. This entry takes **#30**.

**Do not revisit unless:** `gh`'s no-PR exit code changes, or a work-branch no-PR guard is judged
worth adding.

### #31 — `Q6` resolves on a criterion, not a preference  ·  active

**Decision:** `Q6` (does `BRANCHES.md` retain DONE rows or drop them?) is settled. **Row a
merged+deleted branch when any store cites an artefact produced on it — a CI run ID, control
output, or a SHA quoted as evidence — so the citation resolves to an accounted-for branch rather
than a dangling ref. Otherwise merged+deleted satisfies the header's "until merged+deleted" claim
and no row is required.** A live branch is always rowed; this governs only terminal ones.

**Why a criterion and not a preference.** The header implied DONE rows drop at merge; practice
retained them. Both were defensible, and the ambiguity rode five retained rows and one deliberate
omission. The test makes **every prior choice correct as made**: the four control branches are
rowed because their run IDs are cited in `#24`/`#28`; `gov/close-q12` is not, because `#28` quotes
its refusal output inline and nothing points at the branch itself. The two legacy "disposition
evidence" rows (`fix/scraper-sh-relayout`, `chore/block-metro-debug-build`) are uncited-terminal —
the criterion makes their rows *permitted, not required*, so they are not contradicted.

**Floor, not biconditional.** "No row required" is a floor: a cited branch MUST be rowed; an
uncited one MAY be. The header now states the test where the next writer will read it, so the call
is a rule, not a judgement.

**How you know:** run IDs `31172614745` / `31172624557` / `31172640907` and `a7cc309` / `5459886`
are cited in `#24` (DECISIONS_LOG:589, :617–625); `gov/close-q12`'s only mention is inside `#28`'s
quoted refusal transcript (DECISIONS_LOG:869), not a citation needing a row.

**Number claimed at merge:** `origin/master` re-read immediately before the PR — decision max `### #28`, question max `Q14`, 0 behind. This entry takes **#31**.

**Do not revisit unless:** the shared block adopts a project-wide rule — then this belongs there,
per `Q6`'s own "if they agree, it belongs in the shared block."

### #32 — `#30`'s premise measured: `land` from master exits 1, and always did  ·  active

**Decision:** `#30`'s factual claim at `:948` — that `land` from `master` "runs `gh pr merge` …
finds no PR, and **exits 0**" — is **retracted**. `#30` is append-only and is **not edited**; this
entry supersedes its premise. Measured 2026-08-08 from `master` with the alias guard bypassed
(`gh pr merge --merge --delete-branch`): `no pull requests found for branch "master"`, **exit 1**.
Same machine, same gh 2.93.0, same day as `#28`'s session note.

**Why the contradiction stood for a week.** `#28`'s session note recorded `land` from `master` as
exiting 0 — a silent success — and `#30` was minted against it, asserting it as fact at `:948`
while its own heading already said the premise does not reproduce. The note was never stale; it was
**never measured** — an exit code inferred from the absence of an error line. `#30`'s own no-PR
control tested a *work branch*, not the reported input (`master`), so the contradiction survived
until the reported case was actually run.

**`#30`'s guard stands; only its premise falls.** The `case` guard earns its place on its own
merits — a clear message, no dependence on `gh`'s version-dependent exit code — but it fixes no
live exit-0 defect, because there was none.

**How you know:** `gh pr merge --merge --delete-branch` from `master`, guard bypassed →
`no pull requests found for branch "master"`, exit 1; the bare old-alias body from `master` →
exit 1; a no-PR work branch → exit 1. gh 2.93.0, all measured 2026-08-08.

**Number claimed at merge:** `origin/master` re-read immediately before the PR — decision max `### #31`, question max `Q16`, 0 behind. This entry takes **#32**.

**Do not revisit unless:** `gh`'s no-PR exit code changes. **Rule earned: an exit code is measured
or it is not stated** — sixth in the family after `#24`, `#25`, `#26`, health-app `#183`, and the
close-out's unsatisfiable header gate.

### #33 — The merge-path section described a repo that no longer exists  ·  active

**Decision:** `CLAUDE.md`'s repo-specific *Merge path* section is **struck and replaced with a
live-read, not updated**. As written it stated the ruleset **absent**, the PR arm non-blocking,
`git push origin master` succeeding, and `Q12` **OWED**. All four were true when written and all
four were false by 2026-08-08: ruleset `20573455` (`master-pr-gated`) is `enforcement: active`,
`bypass_actors: []`; a direct push to master is refused `GH013`; `Q12` is `DONE → #28`. One claim
was internally false even then — the prose said *two* layers were absent while the table beneath it
listed *one*.

**Why struck, not updated — `#184`.** A file may not hold transcribed state it cannot keep current.
This section is the same defect as `#184` in the same repo four days later, missed because `#184`'s
grep was scoped to the checker rather than run repo-wide. The ruleset row and the consequence
paragraph are replaced with `gh api repos/Easty11/health-connect-app/rulesets` and what its answer
*means* — durable — instead of what it currently *is* — not.

**Retained:** the ordering rationale (the alias was made the PR motion before the ruleset was set).
That is a decision's reasoning, not a state claim, and `#27` bore it out; it is retensed to past,
not dropped.

**How you know:** `gh api …/rulesets` → `20573455 master-pr-gated enforcement=active`,
`bypass_actors []`; `gh api …/rules/branches/master` → 3 rules (`pull_request`,
`required_status_checks`, `non_fast_forward`); `core.hooksPath` → `.githooks`; `OPEN_QUESTIONS.md`
→ `Q12 · DONE → #28`. **Full-section sweep** run (not line-scoped): the only other transcribed-state
claim in the repo-specific section is `CLAUDE.md:289`'s gh-2.93.0 exit-1 note — a correct hedge,
left as-is.

**Number claimed at merge:** `origin/master` re-read immediately before the PR — decision max `### #31`, question max `Q16`, 0 behind. This entry takes **#33**.

**Do not revisit unless:** the enforcement layers change — which the section now says to read live
rather than transcribe.

### #34 — Shared loop-rules block pruned to invariants; health-app return trip  ·  active

**Decision:** The shared loop-rules block is replaced **verbatim** with health-app's pruned
version (health-app `DECISIONS_LOG #186`): ~259 lines of rules-plus-provenance compressed to 97
lines of invariants only. The block's essays — verbatim-propagation, boundary-criterion,
number-at-merge window/enforcement, session-open rationale, secrets, branch-disposition — are not
lost; they live in health-app's `FEEDBACK_ARCHIVE.md`, and HCA's old block was byte-identical to
health-app's old block (verified), so nothing HCA-specific was in it to lose. Two new standing
rules enter the block — a **severity gate on review** and **governance batching** (≤1 `gov(...)`
commit per session, at close-out) — and a **moratorium** on new governance rules/hooks/mechanisms
until three product items land. HCA's repo-specific sections below `END SHARED LOOP RULES` are
untouched.

**FEEDBACK / archive — no action taken here, and why.** health-app split its 22 numbered §7–28
essays into a new `FEEDBACK_ARCHIVE.md`. HCA's `FEEDBACK.md` is a dated-entry log
(`### YYYY-MM-DD — … [tag]`, 170 lines / 1,949 words), not the numbered-essay structure, so it has
no equivalent section to condense and no archive file is created here. The shared canonical-stores
table now names `FEEDBACK_ARCHIVE.md` as a store type; HCA simply does not populate it, as it does
not populate `ptb-tasks`.

**How you know:** the extracted `BEGIN…END` shared block is byte-identical across both repos
(6,135 bytes, sha256 `622ae8559e81` on both sides); the old HCA block equalled the old health-app
block (259 lines, identical) so the replacement dropped nothing; the session-open regexes in the
new block match HCA's heading forms — `^### #?[0-9]+` hits `### #33`, `^#{2,3} Q[0-9]+` hits
`### Q16` (verified against both stores). CRLF preserved, no lone LF introduced.

**Number claimed at merge:** `origin/master` re-read immediately before the PR — decision max
`### #33`, question max `Q16`. This entry takes **#34**.

**Do not revisit unless:** health-app edits the shared block again — in which case it propagates
here verbatim by the same route, never hand-merged.

### #35 — ExerciseSession record metadata forwarded; payload-log truncation surfaced  ·  active

**Decision:** `workoutMapper` (`src/healthConnect.js`) now forwards three Health Connect
record-metadata fields on every ExerciseSession — `metadata.id`, `metadata.recordingMethod`,
`metadata.device` — all nullable, shared by `fetchWorkoutData()` and `fetchAllData()`. `id` is the
backend idempotency key for `aerobic_sessions.source_session_id`; `recordingMethod` and `device`
are principled inputs to cross-source aerobic arbitration, intended to replace the duration /
package-name heuristics (cross-ref the health-app aerobic ingestion brief). Payload key stays
`workouts`; no contract regeneration; no other mapper changed.

**Empirical field findings (G1) — the gate, read from a real `[HC raw] ExerciseSession sample`,
not from the library type declaration.** Two consecutive syncs 2026-08-10, same session keyed on
`startTime = 2026-08-03T10:26:09Z`; sole writer `com.sec.android.app.shealth`, `exerciseType 79`:
- `metadata.id` = `"10c7f296-5996-48b1-9af9-86f3eaabae52"` — present, a UUID, **stable**
  (byte-identical across both syncs, diffed on startTime identity, not array position).
- `metadata.recordingMethod` = `0` (`RECORDING_METHOD_UNKNOWN`) — present as a key,
  **non-informative** for this writer, and non-informative *regardless of capture mode*: the
  session was genuinely recorded (operator-confirmed), yet Samsung Health still wrote `0`.
- `metadata.device` = `{model:null, manufacturer:null, type:0}` (`TYPE_UNKNOWN`) — present as a
  key, **non-informative** for this writer.

**What was not observed, and for which writers.** Only Samsung Health wrote *any* record in this
window — sleep, HRV (0 records), heart-rate, steps and exercise all carry
`dataOrigin: com.sec.android.app.shealth`. The non-population of `recordingMethod`/`device` is
therefore established **only for Samsung Health**; Garmin, chest-strap and every other writer are
unobserved. The fields are forwarded anyway (nullable, harmless) so a future writer that *does*
populate them (e.g. a chest strap → `device.type 7`, `recordingMethod 1`) reaches the backend with
no further HCA change.

**Why land all three despite two being non-informative.** The keys are *present* (not absent) and
`id` is present and stable → the v2 GUARD's land-all-three arm, not its land-`id`-alone arm.
Non-informative ≠ absent. The arbitration consequence — that `recordingMethod`/`device` give the
Samsung path no signal, so arbitration falls back to overlap-plus-fidelity-rank and the
micro-session floor stays a live open question — is a health-app / chat decision, recorded there,
not resolved here.

**Payload-log truncation — retrospective, not a regression (own commit).** `api.js`'s
`Syncing data:` full-body dump is cut at logcat's 4068-byte max payload (`adb logcat -g`); the
payload serialises `sleep` first, so every later key — `hrv, heartRate, steps, workouts, errors` —
has **never** been observable in that line. Any past debugging that read `Syncing data:` was
reading a partial body. Fixed by a bounded `[HC payload summary]` log (per-key counts + the first
workout's `id`/`startTime`/`exerciseType`/`recordingMethod`/`device`), which stays under the cap
and made G2/G3 observable rather than deductive.

**How you know:**
- **G1** — raw `[HC raw] ExerciseSession sample` captured live over two syncs, parsed
  startTime-keyed; `id` identical across both → stable; paths/values as tabled above.
- **G2** — on the release build, `[HC payload summary]` shows `firstWorkout.id =
  10c7f296-5996-48b1-9af9-86f3eaabae52` in the **outgoing** body (`workouts: 6`), both syncs.
- **G3** — both round-trips carried `recordingMethod: 0` and `device: {…}` in the body and logged
  **no** `Sync error status` / `Sync error detail` (the only failure path in `syncHealthData`) →
  200, not 422 → backend `extra='ignore'` confirmed empirically, not assumed.
- **G4** — offline execution of the *extracted* `workoutMapper` source against `metadata` absent /
  `{}` / present-without-`id`: all return without throwing, forwarded fields `null`. Backend
  null-tolerance stays deductive from `extra='ignore'` (the other repo's gate).
- **G5** — the change touches only `workoutMapper` (+ a separate `api.js` log commit); no other
  mapper, no `SyncScreen` counts, no permission groups.
- **Truncation** — `adb logcat -g` → `max payload is 4068 B`; both pre-change `Syncing data:` lines
  measured at total 4095 / body ~4034 with `contains_workouts_key = false`.
- **Ring-buffer rotation** — a fresh `adb logcat -d` after the syncs returned 0 ExerciseSession
  samples because the device's ring buffer had rotated (earliest live line `12:12` > sync `09:59`);
  this device runs a torrent client that churns the buffer. Future captures: `adb logcat -G 5M`
  (device max; 16M was requested and capped) and/or stream to file, as done here.

**Number claimed at merge:** `origin/master` re-read immediately before the PR — decision max
`### #34`, question max `Q16`. This entry takes **#35**.

**Do not revisit unless:** a non-Samsung writer appears whose `recordingMethod`/`device` carry real
values — that changes the arbitration input, which is a health-app decision, not a re-open of this
forwarding.

---

### #36 — An aggregated step day is attributed to its majority-count writer  ·  active

**Decision:** `aggregateSteps` (`src/healthConnect.js`) emits `sourcePackage` for a day built from
interval records as **the writer contributing the most steps that day**, tallied per writer in a
`Map` and selected at projection by `majorityWriter()`. Ties hold the **first writer seen**
(insertion-order iteration, strict `>`), which is stated in the helper's docstring rather than left
to key ordering. A `>= 23h` daily-aggregate record is unaffected and does not enter the tally: it
already wins outright for `count`, so it wins outright for the writer. Null writers contribute to
`count` but never to attribution.

**Rationale — `#18` does not answer this question, and could not have.** `#18` says HCA forwards
the flat `sourcePackage` alias on every record passed through `safeFetch`. That contract was
written for **per-record** forwarding, where "which writer" cannot arise: each record has exactly
one. Aggregation collapses N records into one row and thereby *creates* the question. One flat
string per row is what the contract's shape allows, so the only open choice is **which** writer,
and that choice is not derivable from `#18`.

**Why majority and not first-seen — a named downstream failure, not a preference.** The recovered
stash (`Q7`) used `??=`, i.e. first non-null writer wins. `#18`'s own closing note records that
Polar reaches the platform two ways — direct AccessLink v4 (health-app `#17`, authoritative) and
`fi.polar.polarflow` via Health Connect — and that the F1 dedup pass must prefer direct-API. So a
day of 100 Polar steps at 07:00 and 5000 Samsung steps at 18:00 ships as `fi.polar.polarflow`, and
F1 discards the whole 5100-step day as a Polar duplicate. **5000 Samsung steps destroyed by a
provenance string naming a writer who contributed 2% of them.** That is strictly worse than the
`'unknown'` sentinel the field replaced: an absent provenance is inert, a wrong one is silently
actionable. Majority-count is the provenance F1 should actually keep.

**Status:** active. Landed with the code it describes, on the same branch, so master never holds
the implementation without its reasoning.

**How you know:** a control extracts `aggregateSteps` and `majorityWriter` **from the source text
on disk** — not a re-implementation — and exercises them over 18 assertions (aggregate precedence
both directions, single- and multi-writer sums, per-writer summing, arrival-order independence,
both tie-break directions, null-writer handling, zero-step attribution, `__proto__`-shaped keys,
emitted shape, count regression). 18/18 pass on the landed code. **Both negative controls
discriminate**, which is what makes the green meaningful:
- against `origin/master`: **17 of 18 fail**; the sole pass is the count regression guard, correct
  because counts are untouched.
- against `fe2ebee` (the `??=` commit this supersedes): **exactly 3 fail**, and they are exactly
  the three majority assertions — multi-writer, the minority-first discriminator, and per-writer
  summing. Every other assertion passes, which is the evidence the rework is surgical rather than
  a rewrite: single-writer days, null handling, aggregate precedence, counts, tie-breaks,
  zero-step attribution, key safety and emitted shape are all unchanged.

**Known limit, deliberate and not a defect:** a multi-writer day still reports **one** writer, so
the minority contributor's steps travel under the majority's package. That is the contract's shape
(`#18`: one flat string per record), not an error in this rule — and it is the safe direction,
because F1 keeping a majority-attributed day costs nothing while F1 discarding one costs the day.

**Do not revisit unless:** F1 dedup gains per-writer splits for a single day — at which point one
attribution per row stops being the right shape at all, and the fix is the payload contract, not
this selection rule. A change in which package F1 treats as authoritative does **not** reopen
this: the rule is "attribute to who actually contributed the steps", which is independent of who
F1 prefers.

**Residual, unchanged by this entry:** `#18`'s How-you-know still owes a Postgres check — non-null
`source_package` rows in `health_connect_record_sources` after one post-deploy sync. This decision
governs the emitter; nothing here verifies the DB.

**Number claimed at merge:** `origin/master` re-read immediately before the PR — decision max
`### #35`, question max `Q19`. This entry takes **#36**.

### #37 — § Merge-disposition synced verbatim from health-app #257 (four-bullet form)  ·  active

**Decision:** HCA's shared-block **§ Merge disposition** is replaced **verbatim** with
health-app master's post-#257 form (health-app merge `939136e`). One bullet is inserted after
**Code merges its own PRs.** — **Origin creates no lane; draft is not a hold.** — and the single
**One exception** bullet is replaced by the two bullets **Holds — do not self-merge…** and
**Un-ratified decisions route to chat…**. The `Number-at-merge` and `This is deliberate` bullets
already matched and are untouched. This is a byte-for-byte mirror under the #16 parity convention:
the shared block is authored from health-app's frame and copied, never hand-merged or localized —
so the `(Supersedes the Q125 two-lane convention.)` parenthetical is carried in unchanged even
though HCA has no local Q125, because breaking byte-equality to "fix" the reference would defeat
the diff-verifiable parity invariant. Edits are confined inside `BEGIN…END SHARED LOOP RULES`; no
repo-specific section and no code or schema were touched, and no OPEN_QUESTIONS change is made
(there is no Q125 in HCA to resolve).

**How you know:** the extracted `### Merge disposition … ` block is byte-identical across both
repos (1,672 bytes, sha256 `bfa82a31176b` on both sides), and the whole `BEGIN…END SHARED LOOP
RULES` span is now byte-identical too (sha256 `97989d8f1261` on both) — full shared-block parity
restored, provable by diffing the two blocks. Copy source read from a fresh `Easty11/health-app`
master checkout (`1505c9c`), not transcribed from the brief.

**Number claimed at merge:** `origin/master` re-read immediately before the PR — decision max
`### #36`, question max `Q20`. This entry takes **#37**.

**Do not revisit unless:** health-app edits the shared block again — in which case it propagates
here verbatim by the same route, never hand-merged.

### #38 — All HC `readRecords` must paginate via `pageToken`; unpaginated reads silently truncate  ·  active

**Decision:** Every Health Connect `readRecords` call **must** follow `result.pageToken` until it is
falsy, accumulating records across pages. A single unpaginated read mirrors the Android SDK default
`pageSize=1000` and, under the default **ascending** order, silently keeps only the **oldest** 1000
records — dropping the recent end. HeartRate is the only record type exceeding 1000 in a multi-day
window (exercise/sleep are single-digit counts), so it alone truncated. All fetchers route through
`safeFetch` (`src/healthConnect.js`), so pagination is centralised there — one seam, all types.
**Order is not relied upon: pagination is the completeness guarantee.** Setting `ascendingOrder:
false` is explicitly **not** the fix — it only flips which end truncates (looks correct on recent
data, silently drops the oldest), so it is banned as a substitute for the loop.

**Corollary — the "a re-sync backfills the gap" assumption was wrong.** A prior working assumption
held that re-syncing would eventually recover the missing recent records. It cannot: ascending order
returns the **same oldest page** on every unpaginated sync, so the recent end never arrives no matter
how many times you sync. A future session must not reintroduce "just re-sync" as a recovery path —
only the wider window (the 30-day deep-sync) plus pagination recovers aged history.

**How you know:** the truncation is confirmed empirically — Deb (user 4) had HR only Aug 23→25
inside a window reaching Aug 31, and 11 of 13 activities showed zero in-window HR while exercise and
sleep coverage were complete over the same window; the asymmetry is exactly the single-page-of-1000,
ascending-order signature. The library default (`pageSize=1000`, `pageToken` on overflow, ascending
order) is `react-native-health-connect@3.5.3` mirroring the Android SDK. The **fix's** behavioural
confirmation — that the recent end now returns — is **operator-side and OWED (see `Q21`)**: per the
unseeable-surface rule, Code cannot verify a post-deploy Railway result from its side; it confirms
only that the code paginates and that CI (`placeholder guard (POSIX)`) is green.

**Number claimed at merge:** `origin/master` re-read immediately before this close-out — decision max
`### #37`, question max `Q20`. This entry takes **#38** (and mints `Q21`). The fix itself landed on
master via **PR #40**, merge `a7d90b6`, before this governance entry.

**Do not revisit unless:** Health Connect changes its default page size or ordering semantics, or a
verified capture shows the loop over-fetching or non-terminating (the 100-page safety cap is a
backstop, not an expected path — if it ever logs, that is the signal to revisit).

### #39 — `feat/hrv-node-dump` instrumentation stripped; its evidence kept as the committed `nodedump.txt`  ·  active

**Decision:** The `dumpTree`/`dumpActiveTree` read-only node-dump instrumentation
(`HRVAccessibilityService.kt`, branch `feat/hrv-node-dump`, head `b66d34b`) is **stripped, not kept
behind a flag** — operator ruling (Luke, 2026-09-21). The branch is **discarded** (not merged; head
recoverable by SHA only until gc). The evidence it produced, `nodedump.txt`, stays on master as the
committed artefact (`6ce4273`, 2026-08-08). Companion decision: the auth-path guard-proof test from
the superseded `fix/hrv-capture-regression` branch was re-landed (PR #44 → `2c2a5a0`); the fix it
guards (`fb3310e`) was already on master **by patch-equivalence** (`git cherry origin/master
7888067` shows `fb3310e` `-`; shared merge-base `8c63856`). Both orphan branches thereby reach
terminal state — one by relanding its only unlanded content, one by discard.

**Rationale:** the instrumentation earned its keep once — the 2026-07-13 redirect, where the dump it
wrote proved the scraper healthy and pointed a "broken scraper" brief at the real cause. But its sole
durable output is that node tree, now a tracked file that `#19` and `Q19` cite. Live dump code on
master is a maintenance surface for a one-shot diagnostic whose result is already captured; the
architecture keeps raw evidence as files, not ad-hoc instrumentation in the shipping path.

**How you know:** `nodedump.txt` is on master at `6ce4273`, byte-identical to the branch's dump (blob
`984e361`); `git grep -E 'dumpTree|dumpActiveTree' origin/master` returns only the `BRANCHES.md`
description line; the guard-proof test is on master (`2c2a5a0`, PR #44) and runs **11/11 PASS**. Both
orphan remote refs were deleted by the operator 2026-09-21 from a local clone (the 2026-09-21 remote
session could not: destructive ref-deletion pushes are refused **HTTP 403** by its egress proxy), so
`git ls-remote --heads origin` now returns **master only** — every loop-close observed.

**Number claimed at merge:** `origin/master` re-read immediately before this close-out — decision max
`### #38`, question max `Q21`. This entry takes **#39**. No new question minted.

**Do not revisit unless:** a future on-device diagnostic genuinely needs live node-tree dumping — in
which case reintroduce it as a gated, tested capability, not ad-hoc instrumentation, and do not assume
`b66d34b` is still recoverable once gc has run.

**Correction (2026-09-21, same session):** an earlier form of this entry (and the `fix/hrv-capture-regression`
`BRANCHES.md` row) said the fix reached master "via an unrelated lineage" with "no merge-base" — that
was a **shallow-clone artifact** of the remote session's checkout (`git rev-parse --is-shallow-repository`
→ `true`; `.git/shallow` present), where truncated history hides the merge-base and makes every commit
read `+`. After `git fetch --unshallow`: merge-base `8c63856`, and `git cherry origin/master 7888067`
shows `fb3310e` `-` (patch-equivalent, already on master) with the other four `+`. The fix landed **by
patch-equivalence**, not an unrelated lineage; the row's original "1 `-`" reading was **correct**, not
stale. No number minted — this corrects #39 in place.

### #40 — Sync diagnostics: build fingerprint + per-stream fetch telemetry, fail-closed generation

**Decision:** The `/health-connect/sync` payload carries two additive top-level keys — `client` (build
fingerprint: `gitSha` from `git describe --always --dirty`, `builtAt`, `appVersion`, `platform`) and
`fetchMeta` (per stream: `received`, `oldestAt`, `newestAt`, `pages`, `truncated`, `endedOnFailure`).
The fingerprint is generated at bundle time into a gitignored `src/buildInfo.js` and is **fail-closed**:
no fallback string, a missing file fails the bundle; the hook is `metro.config.js` (loaded for every
bundle entry point). Pagination + telemetry live in a pure, node-importable `src/fetchMeta.js` that the
app and the sim share. The backend persists these one-row-per-POST in a new `health_connect_sync_events`
table (JSONB `fetch_meta`, first-class **nullable** `git_sha`), spec'd for a health-app session
(`docs/health-app-sync-events-spec.md`). Newest-first fetch and backoff retry are designed but GATED.

**Rationale:** H1 (Q22) — the ~6-day HR lag was the pre-4-Sep unpaginated build never running the `#38`
fix — was un-splittable from the repo because no build fingerprint existed and phones/logcat are
unseeable, so splitting it cost a device `dumpsys` read. A server-side fingerprint makes "which build
wrote this sync" a query (NULL `git_sha` = old build). `fetchMeta.truncated` makes a silent short read
visible instead of the backend accepting a stale series. Fail-closed generation guarantees a real build
always carries a real fingerprint — a missed generation fails loudly, never ships a stale/empty one. New
table not columns-on-`health_connect_syncs`: the fingerprint is per-POST and that table is uq(user,date)
(a POST fans out to many dates). Newest-first/backoff stay gated because the confirmed cause is H1 (the
rebuild fixes it); they are revisited only if Q21.1 fails on a fingerprinted build.

**Status:** HCA side LANDED on master (`8c154c8`, PR #48). Backend persistence + migration OWED
(health-app session; schema migration = HOLD). APK rebuild OWED, sequenced AFTER the backend deploy.

**How you know:** `scripts/fetch-meta-sim.mjs` (`test:fetch-meta`) **22/22 PASS** — a clean >1000-record
fetch returns the full window (`truncated:false`); a mid-pagination failure and a page-cap both set
`truncated:true` and keep the partial; range is epoch-ordered. `node scripts/gen-build-info.mjs` writes a
real fingerprint (`git describe` → `6fd8b3e-dirty`); `git check-ignore src/buildInfo.js` confirms it is
gitignored. `node --check` clean on all touched JS. Design ratified by the operator 2026-09-21 (rulings
1a/2/3 + four amendments).

**Number claimed at merge:** `origin/master` re-read immediately before this close-out — decision max
`### #39`, question max `Q22`. This entry takes **#40**. No new question minted (Q22 carries the
workstream).

**Do not revisit unless:** Q21.1 fails on a fingerprinted build (then implement the gated
newest-first/backoff), or a new HR-lag appears with a non-null `git_sha` and `heartRate.truncated:false`
(a third mechanism — re-open the H3-class read).

---

### #41 — Paged fetch survives a poison page: error carried in fetchMeta, per-day slice resume on failure

**Decision:** `src/fetchMeta.js` gains `paginateWithSlicing()`, wrapping `paginate()`. On the initial
paged fetch throwing (`endedOnFailure`), it resumes from the last good record (`max(startTime)`, or the
whole window if none accumulated) in **per-day UTC slices**, each a fresh `paginate()` call. A slice that
itself fails is recorded as `{ day, error }` in `failedDays` and **skipped**; successful slices are
appended in fetch order (ascending) and deduped across the seam by `metadata.id ?? JSON.stringify(record)`.
`streamMeta()` and the payload `fetchMeta` gain three additive fields: `error` (first failure, string|null),
`failedDays`, `sliced`. `safeFetch()` drives the new function and logs one `[HC] <type>: sliced —
failedDays=[…]` line. Ascending order, `HC_PAGE_SIZE`, `HC_MAX_PAGES` and every existing `fetchMeta` field
are unchanged. **No newest-first, no backoff, no retry.**

**Rationale:** the 30d deep sync stopped **deterministically** at page 3 of Steps (twice, identical
`fetch_meta`), losing 11–12 Sep. A poison page is deterministic, so a retry/backoff would re-hit it and a
newest-first reorder would only move which end is lost — slicing instead **pins the unreadable day** and
recovers every other day. The release APK emits no ReactNativeJS logcat, so an on-device fetch error is
only observable if carried in the payload; `error`/`failedDays` make it a server-side query. The seam key
uses `JSON.stringify(record)` (not a Steps-only field like `count`) because the slice path runs for every
stream — HeartRate carries a `samples` array, SleepSession none — and a re-fetch is byte-identical
(including `metadata.lastModifiedTime`), so this dedups the re-covered record exactly and never merges two
distinct records. This **supersedes** the gated newest-first/backoff option designed in `#40` / Q22.

**Status:** HCA side LANDED on master (this branch, `feat/paged-fetch-slicing`). Device confirmation of
the recovery (steps.sliced / steps.failedDays, 11–12 Sep steps present) is OWED — operator G2, post-merge
30d DEEP SYNC rebuild.

**How you know:** `scripts/fetch-meta-sim.mjs` (`test:fetch-meta`) **56/56 PASS** against the real
`src/fetchMeta.js` — page-3 failure recovers the window via slices (`sliced:true`, `failedDays:[]`,
`truncated:false`); a poison day is named in `failedDays` and skipped while other days recover
(`truncated:true`); a page-1 failure slices the whole window; a clean 5-page reader is byte-identical to
`paginate()` plus `sliced:false`/`failedDays:[]`; the seam re-cover appears exactly once; `streamMeta`
surfaces the new fields and defaults them when absent. `node --check` clean on all touched JS. Seam-key
and branch rulings ratified by the operator 2026-09-22 (rulings 1/2/3 on the S0 report). Backend safety:
health-app `FetchMetaEntry` is `extra="allow"` and `sync()` persists `model_dump()` verbatim (health-app
`#321`), so the additive fields land with no contract or schema change — chat-confirmed against health-app
master before the brief.

**Number claimed at merge:** `origin/master` re-read immediately before landing — decision max `### #40`,
question max `Q22`. This entry takes **#41**. No new question minted (Q22 carries the workstream).

**Do not revisit unless:** the device G2 read shows `failedDays` naming >1 day, or a day that a per-day
slice still cannot read (then the failure is sub-daily and slicing granularity is re-opened), or Q21.1
fails on a fingerprinted build (then the gated newest-first/backoff from `#40` returns).

### #42 — Steps read via HC daily aggregate; raw+sliced path retained as fallback

**Decision:** `src/healthConnect.js` reads Steps via `aggregateGroupByPeriod({ recordType:'Steps',
timeRangeFilter:<local-day, Z-suffixed>, timeRangeSlicer:{period:'DAYS', length:1} })` instead of raw
`readRecords`. A new pure, node-importable `src/stepsAggregate.js` holds the mapping/window/fallback core:
`localDayFilter` (Z-suffixed UTC instants at LOCAL day edges), `pickSourcePackage` (single origin → that
package; multiple → first non-own origin), `bucketToItem`/`bucketsToItems` (map each bucket to the
UNCHANGED per-day item `{date, count, sourcePackage}` + optional `dataOrigins`, skip 0/absent
`COUNT_TOTAL`), and `fetchStepsWithFallback` (injectable orchestrator). `fetchStepsData` and the
`fetchAllData` Steps branch route through `fetchStepsAggregate`. `fetchMeta.steps` gains `mode:'aggregate'`
(success) or `mode:'raw-fallback'` + `aggregateError` (fallback) — additive only. The raw path
(`safeFetch → stepsMapper → aggregateSteps`, incl. `#41` slicing) is retained **only** as the fallback on
any aggregate throw. Other streams unchanged.

**Rationale:** Garmin — the chosen priority step source (watch worn when the phone isn't; revoking its
write is not acceptable) — writes zero-count `StepsRecord`s. The HC SDK throws on those in RAW
deserialisation (`count must not be less than 1, currently 0`) BEFORE the app sees the record, so they are
unfilterable app-side; `#41` slicing only bounds the loss to the day, it cannot remove it.
`aggregateGroupByPeriod` reads `COUNT_TOTAL` per local day and never deserialises the individual poison
record, and HC applies the operator's HC source priority to the total. The time filter MUST be a
Z-suffixed instant at LOCAL midnight: the 3.5.3 RN bridge's `getAggregateGroupByPeriodRequest` routes
through `getTimeRangeFilterLocal`, which does `Instant.parse(startTime).atZone(ZoneId.systemDefault())
.toLocalDateTime()` — `Instant.parse` requires the Z and throws on a naive ISO, and the SDK's period
buckets step from `startTime`, so a mid-day or naive start breaks it. Aggregate mode cannot rank multiple
origins by step count (`COUNT_TOTAL` is one deduped total), so `pickSourcePackage` is a lean pick and the
full origin set travels as `dataOrigins` for when the backend's F1 learns to read it (see Q22).

**Empirical premise (recorded at confidence):** the zero-count records throwing in raw deserialisation is
**Certain** — prod `health_connect_sync_events` (22 Sep, 03:16Z) carried `steps.failedDays` for 2026-09-10
and 2026-09-22, both with the exact SDK message `count must not be less than 1, currently 0.`. Garmin
(`com.garmin.android.apps.connectmobile`) as the writer is **Likely, not proven** — the poison records
never reached us so they carry no `source_package`; `health_connect_record_sources` for 9–13 Sep shows
Garmin as the only writer besides Samsung Health and `unknown`, and xDrip discussion #4351 reports the
identical exception with Garmin Connect writing steps. G2 tests the plan regardless of who wrote them.

**Status:** HCA side LANDED on master (PR #52, this session, `feat/steps-aggregate`). Device confirmation
is OWED — operator G2, post-merge 30d DEEP SYNC rebuild with Garmin's zero-count records still in HC.

**How you know:** `scripts/steps-aggregate-sim.mjs` (`test:steps-aggregate`) **31/31 PASS** against the
real `src/stepsAggregate.js` and the real `streamMeta` — bucket→item mapping incl. sparse and zero-count
days skipped; `sourcePackage` single/first-non-own/own-skipped/null; aggregate-throws → raw fallback with
`mode:'raw-fallback'` + `aggregateError`, items still produced from raw; local-day window emits Z instants
at local-midnight edges and a naive bucket startTime maps to the correct day on a +10:00 device.
`test:fetch-meta` and `test:auth-path` unregressed; `node --check` clean; governance-guard green. Time-filter
ruling verified against the 3.5.3 Kotlin bridge (`getTimeRangeFilterLocal`, `ReactStepsRecord`). Backend
safety: health-app `WriterIdentity` (per-item base of `StepsRecord`) is `model_config=ConfigDict(extra=
"allow")`, so an extra `dataOrigins` field is retained, never a 422 (verified against health-app master,
`backend/routers/health_connect.py`). Decision ratified by the operator this session (all four S0 gates
cleared + the bucket-alignment addition).

**Number claimed at merge:** `origin/master` re-read immediately before landing — decision max `### #41`,
question max `Q22`. This entry takes **#42**. No new question minted (Q22 carries the Steps workstream).

**Do not revisit unless:** G2 shows `steps.mode='raw-fallback'` (HC's aggregate also chokes on the
records — the plan reverts to delete-and-revoke, and `aggregateError` is read), or a source-attribution
defect surfaces where aggregate mode's lean `sourcePackage` pick trips the backend's F1 dedup on a
multi-origin day (then F1 is taught to read the carried `dataOrigins` set).

### #43 — Steps taken per day from the highest-priority writer with data; never summed across writers

**Decision:** Steps are read with ONE `aggregateGroupByPeriod` per origin (`dataOriginFilter:[origin]`)
over the local-day window, not a single aggregate over all origins. Per local day the count is taken from
the highest-priority writer that has data — never a sum. `src/stepsAggregate.js` gains:
`STEP_ORIGIN_PRIORITY = ['com.garmin.android.apps.connectmobile', 'com.sec.android.app.shealth']`
(unlisted origins rank after the list in first-seen/discovery order; `OWN_PACKAGE` never ranks);
`selectByPriority(perOrigin, priority)` (per-day pick + `{date,count,sourcePackage,dataOrigins}` item,
own excluded from dataOrigins); `unionDataOrigins` (first-seen union of the unfiltered discovery read);
`assembleOriginSelection` (assembles the selection from the caught per-origin + discovery reads, isolates
a single origin's failure into `originErrors`, throws only when nothing usable was read). `healthConnect.js`
`fetchStepsAggregate` runs the discovery read + per-origin reads in parallel (each caught) and feeds
`assembleOriginSelection`. `fetchStepsWithFallback`'s contract changes: `aggregate()` now resolves to
`{items, origins, originErrors}`; the aggregate-success `fetchMeta.steps` gains additive `origins`,
`originErrors`, `selection:'priority'`. Raw+`#41`-sliced path retained as the ONLY fallback, taken only
when every origin call throws OR the discovery call throws and no listed origin returned data.

**Rationale:** `#42` read a single aggregate over all origins on the belief that HC's `COUNT_TOTAL` applied
the operator's source priority (dedup across writers). The `#42` G2 read disproved it: `COUNT_TOTAL`
**summed** Samsung Health and Garmin on days both counted the same steps (10 Sep 10507 → 20594; 11 Sep
15589 → 18438). The mechanism assumed in `#42` was wrong. `dataOriginFilter` is honoured by the 3.5.3
bridge (`ReactStepsRecord.getAggregateGroupByPeriodRequest` → `convertJsToDataOriginSet`, verified), so a
per-origin read gives each writer's own daily total, and priority selection takes the fuller record
(Garmin: watch worn when the phone isn't) without ever summing. Per-origin failure is isolated so one
writer's bad read does not lose the others; raw fallback is reserved for a genuinely empty/failed read so
an empty steps array is never POSTed when a writer may have had data.

**Empirical premise (recorded at confidence):** the summing is **Certain** — the `#42` G2 device read
returned the summed totals above and `steps.selection` was the single-aggregate path. Garmin as a
contributing writer is **Likely** (per `#42`: `health_connect_record_sources` 9–13 Sep shows Garmin +
Samsung Health; the summed pairs are consistent with two writers each counting ~the same day).

**Status:** HCA side LANDED on master (PR #54, this session, `feat/steps-origin-priority`). Device
confirmation is OWED — operator G2, post-merge 30d deep sync.

**How you know:** `scripts/steps-aggregate-sim.mjs` (`test:steps-aggregate`) **61/61 PASS** against the
real core + real `streamMeta` — two origins with same-day data → priority origin's count alone (10507, not
21014) with both in `dataOrigins`; priority origin absent → next origin; unlisted-only → first-seen order;
a listed origin outranks an earlier-seen unlisted one; `OWN_PACKAGE` never wins and never appears in
`dataOrigins`, own-only day yields no item; one origin throws → others selected, `originErrors` set, no
fallback; every origin throws → raw fallback; discovery throws + all listed empty → raw fallback naming
discovery, but discovery throws with data present → no fallback. `#42`'s 33 assertions unregressed.
`test:fetch-meta`/`test:auth-path` unregressed; `node --check` clean; governance-guard green.
`dataOriginFilter` passthrough verified against the 3.5.3 Kotlin bridge. Decision ratified by the operator
this session (reader shape, contract change, edge-cases, and the S5(h) fallback refinement).

**Number claimed at merge:** `origin/master` re-read immediately before landing — decision max `### #42`,
question max `Q22`. This entry takes **#43**. No new question minted (Q22 carries the Steps workstream).

**Do not revisit unless:** G2 still shows a summed total on a two-writer day (then the per-origin filter is
not isolating writers as the bridge read implied — re-open the mechanism), or the priority list needs to
become operator-settable rather than a code constant (Q22 S4 sub-point).

### #44 — Background HC sync via Expo background task; `runSync` extracted headless; `client.trigger` records manual vs background

**Decision:** A periodic Expo background task (`expo-background-task`, SDK 56) runs the SAME 7-day sync as
the manual button, unattended, at a 6-hour (`minimumInterval: 360`) cadence. The sync is extracted from
`SyncScreen` into a pure, dependency-injected `src/syncRunner.js` — `runSync({days, trigger, getToken,
fetchAllData, syncHealthData, setLastSync})` reads the token (V5 path), fetches the HC window, stamps
`client.trigger` (`'manual'` | `'background'`) beside the build fingerprint (`#40`), POSTs, and NEVER throws
(returns `{ok, received, data, meta, error}`). The stamp lives in `runSync`, not `fetchAllData`, so
`healthConnect.js` and `api.js` are untouched (the only payload change is `client.trigger`).
`src/backgroundSync.js` defines the task `hc-background-sync` at module scope (Expo requirement), returns
`BackgroundTaskResult.Success`/`Failed`, and is wrapped so nothing in the body can throw.
`ensureBackgroundSyncRegistered()` is idempotent and gates registration on a live `getGrantedPermissions()`
read — it never registers without the `BackgroundAccessPermission`; called from `Root` on app start after
login and from `SyncScreen` after a fresh grant. `app.json` gains
`android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND` in both permission lists; `requestPermissions`
requests `BackgroundAccessPermission`. Deps: `expo-background-task` + `expo-task-manager` at `~56.0.27`. The
manual button is unchanged; the 30-day deep-sync button is untouched. Battery-optimisation exemption is an
operator step (recorded, not coded). Backend acceptance is cadence-based (Q23), not trigger-tagged, because
the trigger is accepted but not yet persisted server-side.

**Rationale:** Sync fired only on app open; the operator opens the app only to sync, so backend HC freshness
was unbounded (health-app `#316` planner labels a record's staleness from the sync record). Health Connect
provides `READ_HEALTH_DATA_IN_BACKGROUND` + WorkManager as the documented path, and
react-native-health-connect 3.5.3 exposes the `BackgroundAccessPermission`. Extracting `runSync` as a pure
DI module (not a static import of `api.js`/`healthConnect.js`, which drag in axios/NativeModules/AsyncStorage
and cannot be imported outside Metro) is what lets the same code run headless AND be exercised by a plain-node
sim — the `fetchMeta.js`/`stepsAggregate.js` source-binding discipline. Gating on a granted-list read rather
than a feature-status call is forced by 3.5.3, which exposes only `getSdkStatus` (no per-feature
availability); absence of the permission from the granted list is the availability signal (request it, treat
denial as unavailable).

**Empirical premise (recorded at confidence):** `expo-background-task` is the SDK 56 scheduler and its
`minimumInterval` is in MINUTES with a 15-minute floor — **Certain**, read from the 56.0.27 tarball's
`BackgroundTask.types.d.ts` (`expo-task-manager ~56.0.27` is a direct dependency; the task is defined via
`TaskManager.defineTask`). `BackgroundAccessPermission` is accepted by `requestPermission` and returned by
`getGrantedPermissions`, and 3.5.3 exposes no per-feature availability call — **Certain**, read from the
react-native-health-connect 3.5.3 typings (`types/index.d.ts`, `index.d.ts`, `constants.d.ts`). The backend
accepts `client.trigger` without a 422 but does not persist it — **Certain**, read from health-app master
`4f13349` (`ClientInfo` `extra="allow"`; the `health_connect_sync_events` INSERT writes only named columns,
no `trigger` column, no raw-`client` JSON). WorkManager deferral of the exact fire time to a
maintenance window (unlocked/charging) is **Likely** — the documented Android behaviour, to be confirmed by
G2's row cadence.

**Status:** HCA side LANDED on master (PR #56 → merge `a1484ca`, `feat/background-sync`). Device
verification is OWED — operator G2, post-merge, multi-day (rebuild + install, grant the permission, set the
app Unrestricted in Samsung battery settings, then do not open the app for 48h).

**How you know:** `scripts/background-sync-sim.mjs` (`test:background-sync`) **19/19 PASS** against the real
`src/syncRunner.js` — the ok path stamps `trigger` and returns the summed `received`; a POST failure returns
`{ok:false}` with no throw; a missing token returns `ok:false` with NO fetch and NO POST; `trigger`
propagates into `client` for both values with the build fingerprint preserved beside it; registration is
`false` without `BackgroundAccessPermission` and `true` with it. `test:auth-path` / `test:fetch-meta` /
`test:steps-aggregate` unregressed; `node --check` clean on every touched file; governance-guard
(`placeholder guard (POSIX)`) green on PR #56. The Expo and health-connect API facts are read from the
published 56.0.27 / 3.5.3 tarballs (cited above). `npm run android` was NOT run on Code's side — no Android
SDK in the session (the real build + install is operator G2). Ratified by the operator this session: branch
`feat/background-sync`, the `runSync` DI + return-shape refinements, the cadence-based G2, and the Q23
health-app follow-up.

**Number claimed at merge:** `origin/master` re-read immediately before landing — decision max `### #43`,
question max `Q22`. This entry takes **#44**. `Q22` closed → `#44` (both arms, on operator-pasted prod
reads); `Q23` minted (OWED — the health-app `trigger` column follow-up).

**Do not revisit unless:** G2 shows zero background rows over 48h with no manual opens (then the task never
fired — read battery-optimisation state and HC feature status from the phone before re-designing), or the
schedule needs to move off the phone (a native WorkManager module or a server-side trigger — a different
brief; explicitly out of scope here).

### #45 — Background permission requestable on an already-permitted install

**Decision:** A dedicated single-permission request + a dedicated button let an install that already holds
the base `READ_*` set grant the background-read permission. `healthConnect.requestBackgroundPermission()`
requests only `[{accessType:'read', recordType:'BackgroundAccessPermission'}]` and returns whether
`getGrantedPermissions()` then includes it. `src/backgroundPermission.js` (pure, node-importable) holds the
decision logic: `shouldShowEnableBackground({basePermissionsGranted, granted})` (base granted AND background
missing) and `runEnableBackground({requestBackground, register})` (request, then register only on a grant).
`SyncScreen` shows an "Enable background sync" button under the status line exactly when base permissions are
granted but background is not; on tap it runs `runEnableBackground` wired to `requestBackgroundPermission` +
`ensureBackgroundSyncRegistered`, refreshes the status line on a grant, and on a denial sets the status to
"off (denied — check Health Connect app permissions)". The button hides once granted. `syncRunner`, the
background task body, and the 6h interval are untouched.

**Rationale:** `#44` gated background-sync registration on `BackgroundAccessPermission` but only requested it
inside the first-run grant flow, whose button is gated on the base `READ_*` set being MISSING
(`!permissionsGranted`, which flips true the moment `requestPermissions()` returns any granted permission,
independent of the background one). On an install that already had base permissions — the operator's phone —
that button never shows, so the background permission was never requested and background sync stayed
"off (permission off)" with no in-app path to fix it. Health Connect's own app-permissions screen showed no
background toggle on that device (operator-reported 22 Sep), so a dedicated in-app request is the only path.
Requesting the permission alone (rather than re-running the full array) is what surfaces the incremental
prompt on an already-permitted install.

**Empirical premise (recorded at confidence):** `requestPermission` accepts a single-item array in 3.5.3 —
**Certain**, from the typings (`requestPermission(permissions: (...)[])`). The base-permissions button hides
once base perms exist regardless of the background permission — **Certain**, from `SyncScreen` (`!permissions
Granted`, set true on any non-empty grant). Whether the OS actually shows a background-permission prompt on
this device/HC version — **unverified from Code** (unseeable surface): G2 confirms it. If the prompt never
appears and the result is denied, HC's background-read feature is unavailable on this device/HC version — a
plan change, not a code change.

**Status:** HCA side LANDED on master (PR #58 → merge `2b1d5ac`, `feat/background-permission-button`). Device
verification is OWED — operator G2 (rebuild, open app, tap Enable background sync, accept the prompt; pass =
status flips to "Background sync: on").

**How you know:** `scripts/background-permission-sim.mjs` (`test:background-permission`) **10/10 PASS**
against the real `src/backgroundPermission.js` — the button is hidden before base permissions exist and once
background is granted, SHOWN only in the base-granted/background-missing gap; a grant runs registration
exactly once; a denial runs it zero times. `test:background-sync` / `test:auth-path` / `test:fetch-meta` /
`test:steps-aggregate` unregressed; `node --check` clean; governance-guard (`placeholder guard (POSIX)`)
green on PR #58. `npm run android` NOT run on Code's side (no Android SDK) — the real build + tap is
operator G2. Cross-ref `#44` (the registration gate this makes reachable).

**Number claimed at merge:** `origin/master` re-read immediately before landing — decision max `### #44`,
question max `Q23`. This entry takes **#45**. No new question minted (a bug-fix follow-on to `#44`; `Q23`
carries the remaining trigger-persistence follow-up).

**Do not revisit unless:** G2 shows the prompt never appears and the permission cannot be granted in-app
(then HC's background-read feature is unavailable on the device/HC version — the schedule cannot live on the
phone via Health Connect, and the off-phone alternatives named in `#44` become the fork).

### #46 — Background permission declared in the native manifest (this repo builds from committed `android/`)

**Decision:** `READ_HEALTH_DATA_IN_BACKGROUND` is declared in
`android/app/src/main/AndroidManifest.xml`, beside the eleven existing `health.READ_*` permissions.
`app.json` keeps the permission too (harmless; correct if prebuild is ever run) but is not the source that
reaches the build. Manifest line only — no prebuild introduced, no other native change.

**Rationale:** this repo is bare workflow — `android/` is committed and compiled directly, and there is NO
`expo prebuild` step in `package.json` or the build path. So `app.json` `android.permissions` (where `#44`
added the background permission) and the `react-native-health-connect` plugin config never reach the build.
The installed APK therefore never declared `READ_HEALTH_DATA_IN_BACKGROUND`, which is why the OS showed no
background toggle and `#45`'s "Enable background sync" button had nothing to grant. The manifest is the only
declaration site that this build path reads.

**Empirical premise (recorded at confidence):** the manifest listed the eleven `health.READ_*` permissions
and NOT the background one — **Certain**, from the tree (`android/app/src/main/AndroidManifest.xml` before
this change). No prebuild step exists — **Certain**, from `package.json` scripts (no `prebuild`; the build is
`expo run:android --variant release` against the committed `android/`). That the OS All-permissions screen
will now list the background item — **Likely**, pending G2 (the operator's on-device read).

**Status:** LANDED on master (PR #60 → merge `fd50198`, `fix/manifest-background-permission`). Device
verification OWED — operator G2 (rebuild; the OS "All permissions" screen lists a background/health item; tap
Enable background sync; status flips to on).

**How you know:** manifest well-formed after the edit — `xmllint --noout` and `python xml.dom.minidom.parse`
both pass; 12 `health.READ_*` permissions present. Governance-guard (`placeholder guard (POSIX)`) green on
PR #60. `npm run android` NOT run on Code's side (no Android SDK) — the rebuild + on-device read is
operator G2. Cross-ref `#44` (added the permission to `app.json`, which this makes effective) and `#45`
(the in-app request/button, which had nothing to grant until this).

**Number claimed at merge:** `origin/master` re-read immediately before landing — decision max `### #45`,
question max `Q23`. This entry takes **#46**. No new question minted.

**Do not revisit unless:** a prebuild step is introduced (then `app.json` becomes the source of truth and the
manifest declaration is regenerated from it — keep the two in sync until then), or G2 shows the OS still lists
no background item with the manifest declaring it (then the permission name or HC version is wrong — re-check
against the installed HC provider).

### #47 — Client stores the renewed sync token; a background 401 surfaces as "sign in required"

**Decision:** `runSync` takes two injected hooks. `setToken` — after a successful POST, if the response
carries `renewed_token` as a non-empty string, it is stored via `api.storeToken` (the same two writes login
makes: `AsyncStorage` `@health_app_token` + `mirrorTokenToNative`). `onAuthExpired` — on a 401, the background
task stamps `@hc_needs_sign_in` with the time of the FIRST 401 (same AsyncStorage as the last-sync time). Both
are best-effort and never throw; a 401 is never retried. The pause renders as "Background sync: paused — sign in
required (since <time>)" on the login screen (Root's logged-out branch) and on the sync screen's status line;
a successful login clears it. Both manual and background syncs store the renewed token. Separately, the
full-payload `console.log('Syncing data:', …)` in `api.syncHealthData` is removed; the bounded
`[HC payload summary]` line is the only payload log.

**Rationale:** prod tokens expire after 7 days. `#44` background sync got a 401 on the first run after expiry;
the interceptor cleared the token and every later run exited `no auth token` — silently, the only symptom being
`health_connect_sync_events` rows stopping. Any fixed lifetime fails identically for an app the operator never
opens; health-app `#325` makes every successful sync return a fresh token, and this stores it. Rejected: a
long-lived device token (still a cliff; larger blast radius if leaked).

**Divergence from the brief (placement, not scope):** the brief put the paused line on the sync screen only. A
401 clears the token, and Root never mounts the sync screen without one — so the user lands on the LOGIN
screen, and a sync-screen-only line would be unreachable in exactly the case it exists for. The line is
therefore also rendered on the login screen (re-read on logout and on every return to the foreground, because
the interceptor clears the token a moment before runSync writes the flag).

**Empirical premise (recorded at confidence):** health-app master carries `renewed_token` on the sync response
— **Certain**, health-app `#325` merged as PR #251 → `01d9c38`. `api.syncHealthData` returns `response.data`
and the 401 interceptor clears `@health_app_token` + username and emits `AuthExpired` — **Certain**, from the
tree at `bb94b67`. Railway has redeployed `#325` — **Unverified by Code** (G2 reads it implicitly: the first
sync after sign-in either renews or does not).

**Status:** implemented on `feat/sync-token-renewal`. Device verification OWED — operator G2: commit
`package-lock.json` first so the fingerprint is clean; rebuild; sign in; confirm "Background sync: on"; leave
the app 8+ days. Pass = `health_connect_sync_events` rows every ~6h continuously past the 7-day mark from
sign-in, all on the new `git_sha`, no `-dirty`.

**How you know:** `scripts/background-sync-sim.mjs` (source-bound to `src/syncRunner.js`) — 42 checks, the
original 19 unregressed plus: (f) `renewed_token` present → `setToken` called once with it; (g) absent / empty /
non-string / undefined response → not called, and a throwing `setToken` leaves the sync ok; (h) 401 →
`onAuthExpired` called once with trigger + timestamp, no token stored, ok:false; 500 → not called; a throwing
`onAuthExpired` never makes runSync throw; (i) source-binds on the committed text: the api.js 401 interceptor
clears `TOKEN_KEY`, `storeToken`'s body, the payload dump gone, both background injections present, login
clears the flag. Negative control: with the source changes stashed, 8 checks fail. All five sims green;
`node --check` on the three plain modules; `Root.js`/`src/SyncScreen.js` parse (esbuild, JSX loader). Cross-ref
`#44`, health-app `#325`.

**Number claimed at merge:** `origin/master` re-read immediately before landing — decision max `### #46`,
question max `Q23`. This entry takes **#47**. No new question minted.

**Do not revisit unless:** the backend stops returning `renewed_token` (then this is inert, not broken — the
cliff returns), or a revocation requirement appears (sliding renewal keeps a leaked token alive while it
keeps syncing).

### #48 — Background sync initialises Health Connect at the fetch choke point; an all-failed fetch is `ok:false`, not Success

**Decision:** (1) `fetchAllData` awaits `initializeHealthConnect()` as its first step. If it returns false, the
fetch returns `failedFetchResult` — every stream errored, `HC_NOT_INITIALIZED` on each `fetchMeta` entry
(`received:0`, `endedOnFailure:true`) and once in `errors[]`, `periodDays`/`client` preserved. (2) `runSync`
still POSTs, then returns `ok:false` when **every** stream carries an error **and** nothing was read
(`fetchFailureReason`); the last-sync stamp is skipped, the renewed token is still stored. A partial fetch (any
record read) and an honestly empty window (no errors) stay `ok:true`. The background task therefore returns
`Failed` and WorkManager backs off and retries. (3) `ensureBackgroundSyncRegistered` and SyncScreen's status
read await init before `getGrantedPermissions`; SyncScreen reports `not registered: <reason>` instead of
inferring "on" from the permission alone. (4) The scheduled run reads 30 days (`BACKGROUND_WINDOW_DAYS`);
manual buttons keep 7 / 30. Supersedes `#44`'s "the SAME 7-day sync" for the background task only.

**Rationale:** the background task runs in a fresh process where nothing has called `initialize()`. The native
client is `lateinit` and every call goes through `throwUnlessClientIsAvailable` — `readRecords`,
`getGrantedPermissions` and the rest — so every read rejected `Health Connect client is not initialized`;
`safeFetch` absorbed it per stream and the payload went out empty. `runSync` then returned `ok:true` on any
200 (`syncRunner.js:110` at `0c2f982`), so WorkManager saw Success and never retried. Init lives at
`fetchAllData` rather than in the task body because it is idempotent (`getOrCreate`) and every caller needs it.
Rejected: throwing from `fetchAllData` (loses the telemetry POST the server needs to see the event); `ok:false`
on any stream error (a partial is a real sync); a top-level `fetchMeta.error` string (below).

**Divergence from the brief — S2 error shape (operator-ratified):** the brief said "error recorded in
fetchMeta … a top-level error". `docs/health-app-sync-events-spec.md` types the server field
`fetchMeta: dict[str, FetchMetaEntry]`, so a bare string key risks a 422. The error rides each per-stream entry
(`FetchMetaEntry` is `extra="allow"`; `error` already rides every entry) plus `errors[]`. The operator
ratified this shape and ruled it not to be changed. **Unverified by Code:** the *deployed* schema — the
backend host is blocked by this session's egress proxy, so the spec doc is the only source read.

**Empirical premise (recorded at confidence):** the field failure — sync events 59/60, `hr_received 0`, the
not-initialized error every day, server time ~40 ms, installed build `0c2f982` on events 57–64 — is
operator-/brief-reported from health-app (`Q207`/`#369`/`#370`), **not re-observed by Code**. Library behaviour
is **Certain**: read from `react-native-health-connect@3.5.3` (`HealthConnectManager.kt` — `lateinit`,
`isInitialized`, `throwUnlessClientIsAvailable` on `getGrantedPermissions` and `readRecords`). That the
cold-start registration in `Root.js` was also failing silently is **Likely**, inferred from the same guard —
the existing registration probably survived only because WorkManager persists it from an earlier "Enable
background sync" tap.

**S3 (no change):** `READ_HEALTH_DATA_IN_BACKGROUND` is declared (`AndroidManifest.xml:18`, `#46`) and requested
on the foreground path after `initialize()` (`healthConnect.js` `requestPermissions`,
`requestBackgroundPermission`); the library maps `BackgroundAccessPermission` to it
(`PermissionUtils.kt:26-27`, granted read `:65-67`). Official docs say a background read without it "may result
in an error" (HealthPermission reference, developer.android.com) and that the feature depends on the installed
Health Connect version (`FEATURE_READ_HEALTH_DATA_IN_BACKGROUND`) — **not** a guarantee it throws. The library
has no feature-status call, so the grant list stays the only gate. The device's Android version was not
established; whether a background read succeeds without the permission is **not verified**.

**Behaviour change on the manual path (consequence, not scope):** an all-failed manual sync now shows an error
instead of a zero-record success. Fetch windows and the POST shape are unchanged.

**Status:** implemented on `fix/background-sync-init` (PR #64). Device verification OWED — operator G2 (below).
Held, unchanged: `Q23` (`client.trigger` persistence; a schema change, HOLD in health-app). Server-side siblings
(health-app `Q208`) are not this repo's concern. Cross-ref health-app `#370`.

**How you know:** `scripts/background-sync-sim.mjs` (source-bound to `src/syncRunner.js` and
`src/fetchMeta.js`) — 41 PASS at `0c2f982`, 59 now (+18): (j) `failedFetchResult` — every stream errored, all
`fetchMeta` values are objects (no bare string), `errors[]`/`periodDays`/`client` preserved; (k)
`fetchFailureReason` — all-failed → reason; errored-but-read, some-errored, empty-honest, no-meta/`null` → null;
(l) `runSync` on an all-failed fetch → `ok:false`, POST sent once, no last-sync stamp, renewed token stored,
data/meta still returned; (m) source-binds — `fetchAllData` awaits init before its first `safeFetch(` and
returns `failedFetchResult`, registration awaits init before `getGrantedPermissions`, the background window is
30 and wired. **Negative controls:** disabling the S2 failure branch fails 3 checks; the S1 init, 1; the S4
init, 1; the window at 7, 1 (the S5 assertion) — counted on check lines, not the summary line. All five sims green. CI `placeholder guard (POSIX)` green on `40902ca`.

**Device verification (OWED, operator + Code):** install the new build; let one scheduled run fire; read the new
`health_connect_sync_events` row — `hr_received > 0`, no error, `period_days 30`, server time in seconds not
ms; `git_sha` is the new build's, no `-dirty`. Overlap check for health-app `#371`: trigger a manual sync during
a scheduled one — both return 200.

**Number claimed at merge:** `origin/master` re-read immediately before landing — decision max `### #47`,
question max `Q23`. This entry takes **#48**. No new question minted.

**Do not revisit unless:** the server schema is read live and accepts a top-level `fetchMeta` string and the
operator wants it (the shape is ratified, so only on their say-so); `react-native-health-connect` gains a
per-feature availability call (then gate registration on it, not the grant list); or the device check shows a
background read succeeding or failing in a way that contradicts the S3 reading above.

### #49 — The health-app `#371` overlap proof is a natural overlap in the backend HTTP log, or a debug control — not a manual tap during a scheduled run (supersedes part of `#48`)

**Decision:** supersedes ONLY the sentence in `#48`'s *Device verification* paragraph that reads "Overlap check for
health-app `#371`: trigger a manual sync during a scheduled one — both return 200." The proof is now either (a) a
**natural overlap** between two real syncs in the backend HTTP log (read on health-app's side), or (b) a **debug
control firing two syncs back to back** — a companion change that is **not built and not scheduled here**; it
would have to bypass the sync buttons' `disabled={syncing}` guard (`src/SyncScreen.js:284,294`). Everything else
in `#48` stands, including the scheduled-run row check (`git_sha`, `hr_received > 0`, no error, `period_days 30`,
server time in seconds). `#48` is locked and is not edited; this entry is the supersession.

**Rationale:** health-app `#380` (5 Oct), as relayed by the operator: a sync takes ~8 s while the scheduled worker
drifts 0–4.5 min from its slot, so a manual tap landing inside a scheduled run is not reliably hittable — an
instruction an operator can follow but not reproduce on demand. The guard is real and narrower than it sounds:
`disabled={syncing}` is sync-screen React state, and `src/backgroundSync.js` never consults it, so it blocks two
manual taps overlapping, not a manual tap against a scheduled run. That is why a back-to-back debug control would
have to bypass it. Rejected as a hold-over: keeping the old method as the acceptance step, which can pass or fail
on timing luck rather than on the server's behaviour.

**Status:** docs-only; no code change, no new question. Operator device step 2 collapses into the scheduled-run row
check; the overlap proof lives with health-app. `Q23` (`client.trigger` persistence) stays HELD, unchanged.

**How you know:** the 8 s / 0–4.5 min figures and the `#380` ruling are **relayed, Unverified by Code** — health-app
is outside this session's repository scope and `#380` was not read. The guard is **Certain**, from the tree at
`52f9d4d`: `disabled={syncing}` at `src/SyncScreen.js:284` and `:294`; `src/backgroundSync.js` has no reference to
it. Old-method text located before editing: `ROADMAP.md:127`, `closeout.md:53` (both as named in the brief),
plus `closeout.md:32` (names the item, no method) and `DECISIONS_LOG.md:1821` (inside locked `#48`, left as written).

**Number claimed at merge:** `origin/master` re-read immediately before landing — decision max `### #48`, question
max `Q23`. This entry takes **#49**. No new question minted.

**Do not revisit unless:** the debug control is actually built (then record how it bypasses the guard and whether
it ships in release builds), or health-app changes how it proves overlap.

### #50 — `#48`'s device verification (G2) is met on build `52f9d4d`; evidence relayed from health-app `#377` (supersedes `#48`'s Status line)

**Decision:** supersedes ONLY `#48`'s *Status* line ("Device verification OWED — operator G2") and the
scheduled-run half of its *Device verification* paragraph. G2 is **met**: a build containing `#48` ran scheduled
background syncs on a 6-hourly cadence with a 30-day window, no errors, and ~29.4–29.6k heart-rate records per
run — the field failure `#48` exists to fix (`hr_received 0`, "client is not initialized", every run) is gone.
`#48` is locked and not edited. The overlap proof (health-app `#371`) is NOT part of G2 and stays with
health-app per `#49`. `Q23` (`client.trigger` persistence) stays HELD, unchanged.

**Rationale:** `#48` shipped with its verification explicitly OWED (operator G2). The repo's discipline is that a
locked entry's claim is superseded by a new entry, never edited, so the store does not carry "OWED" for a check
that has since passed.

**Evidence (relayed — health-app `#377`, 5 Oct, is outside this repo's scope and was not read):**
- Installed build `git_sha` `52f9d4d`, built 2026-10-04T00:02:06Z; the operator's `compare e3e2333...52f9d4d`
  read **ahead**.
- `health_connect_sync_events` ids **66–68**, `synced_at` 2026-10-04 12:08:42Z / 18:09:24Z / 2026-10-05
  00:09:43Z — intervals 6h00m42s and 6h00m19s (computed here from the relayed timestamps); `period_days 30`; no
  errors; `heartRate` received ≈ 29.4–29.6k.
- The operator saw "Last background sync 05/10/2026 04:09:31" at first app open after the last row.

**Verified by Code in this tree (Certain):** `e3e2333` is an ancestor of `52f9d4d`, and `52f9d4d` is on master, so
the installed build contains `#48`'s code. `52f9d4d` was committed 2026-10-03T23:44:30Z, 17 minutes before the
relayed build time — consistent.

**Not established by this evidence:** (1) the "server time in seconds, not ms" figure — `#48` listed it as a pass
criterion and it was not in what was relayed; recorded as not covered, not assumed. (2) `#48`'s *S3* open item —
whether a background read without `READ_HEALTH_DATA_IN_BACKGROUND` succeeds. The rows show reads succeeding WITH
the permission, which registration already requires; the no-permission case remains unverified and unchanged.
(3) The relayed local-time "Last background sync" stamp was not reconciled against the server rows — the device's
UTC offset and clock skew are not in the evidence.

**Status:** governance only; no code change, no new question.

**How you know:** the rows and build SHA above are **relayed, Unverified by Code**; the ancestry and commit-time
facts are **Certain** from `git merge-base --is-ancestor e3e2333 52f9d4d`, `git merge-base --is-ancestor 52f9d4d
origin/master`, and `git log -1 --format=%cI` on both commits at `ea5bedc`. Cross-ref `#48`, `#49`, health-app `#377`.

**Number claimed at merge:** `origin/master` re-read immediately before landing — decision max `### #49`, question
max `Q23`. This entry takes **#50**. No new question minted.

**Do not revisit unless:** the sync-events rows are found not to be what `#377` reports, or the scheduled cadence
regresses on a later build (then `#48`'s init path is the first suspect).

### #51 — The "Last background sync" line shows a relative age, amber past 13 h, with the absolute time secondary (closes the 9 Oct FEEDBACK item; `Q25` stays open)

**Decision:** the status line leads with a relative age (`Last background sync: 3 h ago`), turns amber and bold
past **13 h**, and keeps the absolute time as a smaller second line. Never-ran reads `never` and is **not** amber (a
fresh install has not had a chance; amber means a run is overdue, which needs a last run to be overdue against). An
unreadable stamp reads `unknown` and **is** amber (it cannot be called fresh). A stamp slightly in the future is clock
skew and is clamped to `just now`. Units floor, so `59 min` never prints as `60 min ago`. The screen re-renders each
minute, so an open screen cannot keep saying `1 h ago` through a silence. The logic is a pure module,
`src/syncAge.js` (`describeSyncAge`), so the sim runs the real code.

**Rationale:** on 8-9 Oct the background run was silent for about 40 h (`Q25`) and the line showed a bare locale date,
so nothing on screen said the data was old, and a misread date cost a diagnostic round (FEEDBACK, 2026-10-09). The
**13 h threshold is the same one health-app uses** for its Health Connect delivery gate (two 6 h background intervals
plus an hour of slack; operator brief 9 Oct, ratified for health-app as its `#406`), so the phone and the home load card
agree about when data is late.

**Status:** landed via PR #70 (merge `845f8c4`); no native or manifest change, no schema. **OWED (operator):** a look at
the amber rendering on a phone, on the next build. Governance only otherwise.

**How you know:** `npm run test:sync-age` (`scripts/sync-age-sim.mjs`, source-bound to `src/syncAge.js`) passes at
stamps **1 h** (`1 h ago`, not amber), **14 h** (`14 h ago`, amber) and **3 days** (`3 d ago`, amber), at the 13 h
boundary (exactly 13 h not amber, 13 h 1 min amber), at the 48 h hours-to-days switch, for never-ran, an unreadable stamp
and a future stamp; the six existing sims still pass; `src/SyncScreen.js` parses (esbuild). **Not verified:** the
rendering on a device; the screen's minute tick (it is three lines of React state and was not run).

**Do not revisit unless:** health-app's Health Connect amber gate moves (keep the two thresholds equal), or the background
interval changes from 6 h.

### #52 — The device gate for PRs #69 and #70 is met on build `d2d42b8` except two items; evidence relayed from the operator (supersedes `#51`'s device-look line in part)

**Decision:** supersedes ONLY the "**OWED (operator):** a look at the amber rendering on a phone" half of `#51`'s *Status*
line, and the device gate named in the 9 Oct close-out for PR #69 (`closeout.md`, ROADMAP "Next action" item 1). `#51` is
locked and not edited. On the operator's device evidence of **10 Oct 2026**, a build from master `d2d42b8` installed over
the existing app with no uninstall, the following are **met**: the launcher label reads "Pocket EP Sync"; the app opens with
no permission prompt and shows SYNC and DEEP SYNC; "Open Health Connect" opens Health Connect; the "Last background sync"
line shows a relative age ("x h ago") with the absolute time secondary; the accessibility service is still ON after the
install-over.

**Still OWED, not reported (so not met):**
1. **The amber rendering.** The evidence says the line shows a relative age; it does not say the line was seen amber. Amber
   needs a last background run older than 13 h, which is a silence, so it is unobserved. The sim (`#51`) covers the logic,
   not the paint.
2. **The registration-once logcat check** (the 9 Oct close-out's step 4: open and close the app three times and expect no
   "Enqueuing worker" line on the re-opens). It was not reported. It bears on `Q25`'s lost-chain candidate.

**Rationale:** the repo's discipline is that a locked entry's OWED claim is superseded by a new entry, never edited, so the
store does not carry "device gate OWED" for checks that have since passed, and does not claim the two that were not
reported.

**Evidence (relayed, Unverified by Code):** the operator's list above, as reported on 10 Oct 2026. The installed build is
stated as "from master `d2d42b8`"; the build's own embedded `git_sha` was not relayed.

**Verified by Code in this tree (Certain):** `eed6492` (the merge of #69), `845f8c4` (the merge of #70) and `201daee` are
ancestors of `d2d42b8`; `src/hcSettings.js` and `src/syncAge.js` exist at `d2d42b8`; the label "Pocket EP Sync" is in
`app.json` and `android/app/src/main/res/values/strings.xml`. The part-2 commits `515fc5d` and `98fff88` could not be
tested for ancestry (this clone is shallow); their merge `eed6492` is the check.

**Status:** governance only; no code change, no new question. `Q24` gains an addendum (below it, in `OPEN_QUESTIONS.md`).

**How you know:** the device items are **relayed**; the ancestry and file facts are **Certain** from
`git merge-base --is-ancestor` and `grep` at `d2d42b8`. Cross-ref `#51`, `#50`, `Q24`, `Q25`.

**Number claimed at merge:** `origin/master` re-read immediately before landing: decision max `### #51`, question max
`Q25`. This entry takes **#52**. No new question minted.

**Do not revisit unless:** the amber rendering is observed (or fails to render) on a device, or the registration-once logcat
check is run and shows a re-enqueue on re-open.

### #53 — `HANDOFF.md` is retired and frozen here, mirroring health-app `#413`; it stops being the cross-lane write target (supersedes `#20`'s "established here" as a write target only)

**Decision:** mirrors health-app `#413` (operator ruling, 11 Oct 2026; health-app PR #376, merge `4d56ed8`). Three parts, all by
reference to `#413` rather than restated.
- **`HANDOFF.md` is retired and frozen.** It gains a RETIRED banner directly under its title, in this repo's own wording
  (it names `#53` and `#413`, and points at `closeout.md`). Every existing line is untouched. Nothing is appended to it again.
- **`#20` is superseded as a write target only.** `#20`'s clause "`HANDOFF.md` is established in this repo, closing the
  interruption-ledger asymmetry" stays true as history: the file was established, was used, and is now retired. What `#20` no
  longer does is name this file as where a cross-lane instruction or a receipt is written. `#20`'s four-state vocabulary, its
  shared-block amendment and its G1 breach record are not touched.
- **The destination moves as `#413` moves it.** A cross-lane instruction travels as an addressed paste block; an agreement
  with no brief yet rides `closeout.md`'s pending-commit queue and cold-resume handoff. The principle that an instruction not in
  the repo did not happen stands.

**Rationale:** the ledger had stopped being used. Its last entry is dated 21 Sep 2026 14:55 AEST (the S1 diagnostics line) and
its last commit is `8c154c8` (21 Sep); no commit has touched it since. Over 21 Sep to 11 Oct 2026 `closeout.md` took 13
non-merge commits here, six of them the 22 Sep run of per-landing close-outs. The file holds 8 ledger lines in all. A retired
file that still described itself as the place to write a receipt would be a second handoff surface competing with the live one,
which is the failure `#413` retires it against. HCA's figures are its own and much smaller than health-app's (65 commits);
the conclusion is the same and does not rest on the count.

**Status:** DONE. Governance only: no code, no schema. This repo's half of the cross-repo obligation `#413` named ("`health-connect-app`
is the one other place").

**How you know:** health-app `#413`, read on `origin/master` after a re-fetch on 11 Oct (the heading at `DECISIONS_LOG.md` line
14044; merge `4d56ed8` is PR #376; `HANDOFF.md` line 3 carries its banner). This repo, `origin/master` `de857fd`, after
deepening the shallow clone (it was shallower than the window): `git log --full-history --no-merges --since=2026-09-21` on
`HANDOFF.md` returns nothing; the same on `closeout.md` through 11 Oct returns 13; `grep -rIi 'handoff\.md'` over the tree
(excluding `.git`, `node_modules`, `android`) matches only this log, the `#20` entry, and `ROADMAP.md` line 685, which is a past-tense
record ("`HANDOFF.md` carried the mandated receipt") and is left as history. `FEEDBACK.md` names "CODE HANDOFF" as a chat artefact, not the file.
`CLAUDE.md`, `.claude/commands/closeout.md`, `AGENTS.md`, `scripts/` and `.githooks/` contain no instruction to write `HANDOFF.md`, so no
repoint is owed. The only instruction to write it was the file's own preamble, which the banner now overrides.

**Also done here, then reverted the same day:** `CLAUDE.md` was given a `### Recent landings` block below the shared loop
rules, holding this entry's pointer. HCA had no such block (`#21` records that health-app's carries one and HCA's does not;
the `BRANCHES.md` row for PR #33 says "HCA has no such block"), and the block was added on the brief's instruction (item 5)
without that being checked against `#21`. It was **reverted the same day, 11 Oct 2026, by operator ruling**: `#21` ruled the
ritual-structure divergence INTENTIONAL, health-app's ritual maintains that block at its step 6, and HCA's ritual has no step
that would, so the block contradicted `#21` and would have gone stale. The revert restores `CLAUDE.md` to its pre-`#53`
content. This entry therefore adds no structure; its only lasting changes are `#53` itself and the `HANDOFF.md` banner. No new
decision number: the ruling applies `#21`, it does not mint a rule.

**Number claimed at merge:** `origin/master` re-read immediately before landing: decision max `### #52`, question max
`Q25`. This entry takes **#53**. No new question minted.

**Do not revisit unless:** a cross-lane instruction is lost in transit here and the cause is the absence of a repo-visible
record, in which case the question is the surface (the paste block or `closeout.md`), not a return to a receipt file.

### #54 — Question layer adopted in health-connect-app; live questions migrated; `OPEN_QUESTIONS.md` deleted

**Decision:** Phase C2 of the question-layer brief, governed by health-app `#467` and `#468` (and `#470` for the parity bullet). The 13 live entries in `OPEN_QUESTIONS.md` at master `3c2986b` each end in one destination (below); the 12 `DONE` entries keep their recorded resolutions as mapping rows, with no issue; the file is deleted. In the same change:
1. **Labels.** The nine from health-app (`fork stamp verify watch design pinned stale abandoned build`) created through the REST API with health-app's colours and descriptions (read from its labels endpoint, compared after).
2. **`stale.yml`** and **`docs/design/{README,0000-template}.md`** copied byte-identical from health-app master `b7743c3`. No design docs yet.
3. **Shared block.** `CLAUDE.md` from `## Shared loop rules` through `## END SHARED LOOP RULES` replaced with health-app master's text, verbatim. The slice's sha256 equals health-app's (`d87a881972570dc0…`). The two repo-specific regions edited as declared: the "HCA additions" sentence about `OPEN_QUESTIONS.md` now says a code-state defect is a `bug`-labelled issue, and the `;cc` bullet carries the issue/doc pointers and CHAT DISPOSITION.
4. **`/closeout`.** The stores row becomes Issues + `docs/design` (REST forms with `{owner}/{repo}`); the handoff reads open `fork` issues and design docs not in a terminal state; the pointer no longer names `OPEN_QUESTIONS`; the terminal-state step gains health-app `Q138`'s sweep of `OWED` / `BLOCKED` `BRANCHES.md` rows; the ANCHOR is split into PRECONDITIONS and a single HARD STOP (`Q10`).
5. **Guard.** `scripts/check_governance_placeholders.py` loses its `OPEN_QUESTIONS.md` arm and the comment block explaining the two repos' heading grammar. It is code-identical with health-app's copy again (docstrings and the `main()` advisory string stay repo-local, per the parity bullet). The `OPEN_QUESTIONS.md` deletion follows the guard edit, because the guard exits 2 on an unreadable store.
6. **`ROADMAP.md`.** The work queue's `RESOLVED` / `parked` / `Blocked on` rewritten into the State vocabulary (`Q9`); a Later line "Release signing (own keystore)" (`Q17`).
7. **Citations.** A bare `#N` is a `DECISIONS_LOG` number; an issue or PR is `GH#N`. A historical `Qn` resolves through the map below, and the file itself through git: `git show 3c2986b:OPEN_QUESTIONS.md` is the last commit that carries it whole. The `src/syncRunner.js:92` comment and the `ROADMAP.md` / `FEEDBACK.md` / `BRANCHES.md` / `closeout.md` / `HANDOFF.md` history rows that cite it stay as written.

**Mapping (all 25 headings).** Triage: 3 do-now (`Q9` `Q10` `Q15`), 3 closed by cross-repo ruling (`Q5` `Q16` `Q23`), 4 stamp (`Q1` `Q17` `Q18` `Q19`), 2 verify (`Q20` `Q25`), 1 build (`Q24`), 12 `DONE`. Issues created here: GH#80 to GH#86 (7; six open, GH#81 closed `not_planned`).

| Q | Heading | Destination |
|---|---|---|
| Q1 | SH-relayout cadence vs SDK-migration trigger (#12) | GH#80. Stamp, two-way. |
| Q2 | Native HRV scrape end-to-end to DB, post-:355 | Recorded resolution, unchanged: DONE → operator observation (2026-08-16) |
| Q3 | Stale-APK-masked Compose-break defect record | Recorded resolution, unchanged: DONE → `db6f50e` (2026-07-11) |
| Q4 | Day-lag / read-freshness of the HRV scrape | Recorded resolution, unchanged: DONE → operator observation (2026-08-08) |
| Q5 | Historical stale-row reconciliation (τ-window bleed) | Closed by cross-repo ruling: health-app GH#523 (`Q135`). Pre-fix Samsung HRV rows are never reconciled; they retire with `hrv_ms`. The device Room row (`2026-07-09 = 117`) is re-examined only at `Q24`'s loop-close (GH#85), nothing before. |
| Q6 | Does `BRANCHES.md` retain DONE rows or drop them? | Recorded resolution, unchanged: DONE → #31 |
| Q7 | #18's flat-`sourcePackage` contract unfulfilled in `aggregateSteps` | Recorded resolution, unchanged: DONE → #36 (`10651cb`) |
| Q8 | Shared loop-rules block parity is inverted; health-app return trip | Recorded resolution, unchanged: DONE → #26 |
| Q9 | Struck vocabulary survives outside the two swept stores | Resolved this session: `ROADMAP.md`'s work queue rewritten into the State vocabulary (`RESOLVED` → DONE, `parked` / `Blocked on` → BLOCKED with blocker and owner). |
| Q10 | The `/closeout` ANCHOR states required state in the declarative | Resolved this session: the `/closeout` ANCHOR rewritten as PRECONDITIONS (how to reach the state) and HARD STOPS (wrong repo only). |
| Q11 | health-app's `/closeout` still instructs `parked`; ritual divergence ruled | Recorded resolution, unchanged: DONE → #26 |
| Q12 | The guard cannot see server-side ref updates | Recorded resolution, unchanged: DONE → #28 |
| Q13 | The imported block's question-state axis is not the axis this store uses | Recorded resolution, unchanged: DONE → `ff2f3f6` (2026-08-17) |
| Q14 | The shared block still says `parked`; mirror of health-app `Q33` | Recorded resolution, unchanged: DONE → #34 |
| Q15 | Which cross-repo-parity artefacts are governed, and by what rule? | Resolved by the shared-block parity bullet (health-app `#470` (d)), which arrives verbatim in this change. The HCA-verified table is preserved below. |
| Q16 | HCA's `land` guard is owed to health-app's identical alias | Closed by cross-repo ruling: health-app GH#565 (the `land` guard is now a health-app stamp). The local alias is applied per `CLAUDE.md` § Fresh-clone setup. |
| Q17 | Release buildType signed with the debug keystore | GH#81. Stamp, two-way, created and closed `not_planned`; the reminder is a `ROADMAP.md` Later line. |
| Q18 | Scraper canary — the sole HRV path has no failure detection, and the 2026-08-16 read sh… | GH#82. Stamp, two-way, `pinned` (trigger: ring return). |
| Q19 | `parseSleepTimingContentDesc` accepts a meridiem-less clock — a 12-hour phone clock sto… | GH#83. Stamp, two-way, `pinned` (needs a ring to capture the trigger condition). |
| Q20 | `#18`'s `sourcePackage` forwarding is proven for 4 of 5 record types; HRV via Health Co… | GH#84. Verify (operator query first). |
| Q21 | HC pagination fix (`#38`) + 30-day deep-sync: two operator-side post-deploy verificatio… | Recorded resolution, unchanged: DONE → #44 |
| Q22 | HR lags ~6d because the #38 pagination fix has never run on a device (H1 CONFIRMED) | Recorded resolution, unchanged: DONE → #44 |
| Q23 | `client.trigger` is accepted but not persisted; `health_connect_sync_events` has no tri… | Closed by cross-repo ruling: health-app GH#508 (`Q214`), stamped there as a one-way door (migration held). No HCA change; the field already ships. |
| Q24 | Samsung scraper has no live device behind it (ring on warranty); its silence is expecte… | GH#85. Build, two-way, `pinned` (trigger: ring back in service). |
| Q25 | Scheduled background sync went 23 h 48 m (any sync) and ~40 h (background) without deli… | GH#86. Verify (operator). |

<details><summary>Q15's HCA-verified parity table (preserved from the deleted entry)</summary>

| Artefact | Parity status (HCA-verified) |
|----------|------------------------------|
| shared loop block (`CLAUDE.md`) | **G1-governed** — byte-identity, measured, paired-obligation (health-app `#92`) |
| `.github/workflows/governance-guard.yml` | mirrored byte-identical, **ad hoc** (`#24`) — under no named rule |
| `scripts/check_governance_placeholders.py` | **was drifted, undeclared** — HCA carried the retracted "alias calls the same script" claim and the pre-repair `read()`; both fixed (`#29`). `read()` byte-identical; docstrings repo-local by design |
| `.claude/commands/closeout.md` | **undeclared** — HCA 134 lines vs health-app 90 (both counted then) |
| checker `main()` advisory string | **divergent by design** — HCA `"before the fast-forward"` vs health-app `"before it lands"`; left unreconciled |

</details>

**Rationale:** the flat store had no terminal state for "not decided" and priced closure as architecture; health-app moved its questions to typed issues and design docs (`#467`, `#468`). Leaving this repo on the old store would keep two grammars, and the shared block and the guard are propagated by byte-identity or code-identity, so the divergence would have kept costing a reconciliation step each time. Thirteen live entries is small enough to migrate whole; the 12 `DONE` entries already carry their closing decision and need no issue.

**Status:** DONE once the PR carrying this entry merges (a PR cannot name its own merge SHA; read it with `git log --first-parent --grep=question-layer`). Number resolved at master max `#53`, re-read immediately before the merge. Nothing under `src/`, `android/` or `app.json` changed, so no Railway deploy check applies: this repo has no Railway services. The PR contains no schema migration and embeds no unratified call (the brief is a chat-approved triage), so it self-merges on green.

**How you know:** a throwaway script (not committed) parsed `OPEN_QUESTIONS.md` at `3c2986b` and asserted 25 headings `^### Q[0-9]+ — … · STATE` (12 `DONE`, 10 `OPEN`, 3 `OWED`; no `## CLOSED` section), numbering 1 to 25 with no gap, and exactly one destination per heading (13 live = 3 + 3 + 4 + 2 + 1). The issue list read back from the REST API showed 7 non-PR issues, six open and GH#81 closed `not_planned`, with the labels above. Label colours and descriptions compared equal to health-app's. health-app `GH#523`, `GH#508` and `GH#565` were read live (titles `Q135`, `Q214` and the `land` stamp). Health-app `#470` read on master `b7743c3` (the parity bullet is in its shared block). The guard was compared by AST with docstrings removed and the advisory string masked: identical. `.github/workflows/governance-guard.yml` is byte-identical from `name:` down. The ruleset read live at `repos/{owner}/{repo}/rules/branches/master` is active with the required check `placeholder guard (POSIX)`, which supersedes the earlier `[]` reading.

**Not verified:** that `stale.yml` closes nothing it should not at its first scheduled run (every issue here is new); the `Q20` query and the `Q25` commands (written from the source entries' column and package names, not run); that the work-queue facts in `ROADMAP.md` are current (`Q9` translated the vocabulary only).

**Nits, not gates:** the imported shared block names `scripts\gen_governance_view.py` (absent from this repo; the step is optional) and says the stale action closes at 60 days where `stale.yml` says 53. Both are health-app-side wording; byte-identity is the gate here, so neither is edited in transit.

**Do not revisit unless:** a `Qn` citation fails to resolve through the map above or `git show 3c2986b:OPEN_QUESTIONS.md`, or the open `fork` count here shows the tracker has become the old file (health-app `#467`'s trigger).

### #55 — Chat-side writes are approval-gated: health-app `#473` propagated verbatim

**Tier:** ruling

**Decision:** Pointer ruling to health-app `#473` (merged at master `99f6c6f`). A chat-side session writes to the repo or tracker only behind an explicit operator approval given in-turn; one approval may cover a named group of actions, stated and never inferred; a pasted queue or brief authorises nothing by itself. This repo takes the new shared-block bullet (§ Merge disposition, last before "Number-at-merge is unaffected") verbatim. The slice from `## Shared loop rules` through `## END SHARED LOOP RULES` is byte-identical to health-app master `99f6c6f` (sha256 prefix `b7ea48200e4d9520`, checked before and after the copy). Nothing else in `CLAUDE.md` changes. The 1 Nov 2026 instance is recorded in health-app `FEEDBACK.md` §66; no row is mirrored here.

**Reverse-by:** An operator ruling in a later health-app entry, re-propagated here by the shared-block copy; none expected.

### #56 — The deep-sleep confidence module and both DEV panels are deleted (supersedes `#3` and `#4`)

**Decision:** `src/deepSleepConfidence.js` is deleted, and so are the two DEV panels in `src/SyncScreen.js` that drove it: `DEV: VALIDATE DEEP-SLEEP GATE` (`validateNight`) and `DEV: RUN DEEP CONFIDENCE` (`runDeepConfidence`), with their state, handlers, progress and error lines, result panels, and `lastNightWindow()`. Two comments in `src/sleepBasis.js` that pointed at the module now stand alone; no logic change. `#3` (the flagger exists) and `#4` (held back from readiness / Banister pending a threshold review) are superseded: the review will not happen, and nothing is left to wire. ROADMAP `Q3` is struck. The module is recoverable from git history: last whole at `7695f5b:src/deepSleepConfidence.js` (blob `2ce9b52`). `src/contract/sleepStages.generated.js` stays; `gen:contract` still writes it, and it now has no runtime importer.

**Rationale:** Operator ruling, chat, 2026-12-03: device deep sleep is not a readiness input (health-app `#173`). A confidence layer on an input the readiness model does not take has no consumer, and the DEV panels only existed to calibrate it for a wiring that will not happen.

**Status:** active. Two-way door, ratified by the operator in the brief; self-merged on green.

**How you know:** Before the delete, a whole-tree grep for every export (`collapseSleepSessions`, `validateNight`, `flagDeepSegments`, `runDeepConfidence`, the `STAGE` re-export) found `src/SyncScreen.js` as the only runtime importer. After it, the same grep over `src`, `scripts`, `App.js`, `Root.js` and `index.js` returns nothing. All seven `npm run test:*` sims pass. `npx expo export --platform android` bundles, and the bundle carries none of `DEV: RUN DEEP CONFIDENCE`, `VALIDATE DEEP-SLEEP GATE` or `Deep-Sleep Gate`, while `DEEP SYNC (30d)` and `Last background sync` (kept) are present, so the probe can tell the two builds apart.

**Do not revisit unless:** a validated deep-sleep sensor enters the pipeline, or Samsung publishes a validated N3 algorithm (the health-app `#173` trigger).

### #57 — A read-only Hume node dump ships as a second accessibility service in its own process (narrows `#39` to the Samsung scraper)

**Tier:** ruling

**Decision:** Pointer ruling to health-app `#657` (design 0017 U9, operator rulings R1 to R6, 2026-12-04). `HumeNodeDumpService` (`android/.../hume/`) is a read-only node-tree dump of the Hume app (`com.elink.fittrackhealth.pro`, unverified until the first dump), declared in process `:hume` and written to `files/hume_nodedump.txt`. `#39`'s strip ruling stands for `HRVAccessibilityService`; for the Hume app this is the "future on-device diagnostic" its Do-not-revisit clause names. The old `dumpTree` code (`b66d34b`) no longer fetches, so the dump is rewritten to `nodedump.txt`'s format. `MainApplication.onCreate` and `onConfigurationChanged` return early outside the main process.

**Reverse-by:** Delete `hume/HumeNodeDumpService.kt`, its manifest service and `<queries>` entry, `res/xml/hume_dump_service_config.xml` and its string, and the `isMainProcess` guard. Nothing is stored off the device.
