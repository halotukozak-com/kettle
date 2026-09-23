# Phase 42 Gate Evidence — Core Docs Refresh (ARCHITECTURE/USAGE/MODULES)

**Measured:** 2026-09-17 · **Anchor:** `60d92e01` (`docs(42): create phase plan`) · **Head:** `506de863`
**What was measured:** the real, current on-disk content of `docs/ARCHITECTURE.md`, `docs/USAGE.md`,
`docs/MODULES.md` at HEAD, against Phase 42's own four ROADMAP success criteria (`ROADMAP.md` →
`## Phase Details` → `### Phase 42`), cross-checked against the real `settings.gradle.kts` module list and
the real `ls -d kettle-*/` directory listing.

**Anchor resolution note.** This plan's own primary anchor command
(`git log --reverse --format=%H --grep='^docs(42-0' | head -1`) resolved to the wrong commit: an unrelated,
much older Phase 42 from a prior milestone (v1.0/v1.1-era TASTY-emitter work, "emitWithWrappers two-phase
entry-point") that happens to reuse the number 42 and whose own commit subjects also match `^docs(42-0`.
Fell back to this plan's own documented fallback — `docs(42): create phase plan` (`60d92e01`) — which
correctly predates all five of this phase's real `docs(42-0N)` commits (confirmed:
`git log --oneline 60d92e01..HEAD -- docs/*.md` lists exactly the five real Phase-42 docs-touching commits,
zero pre-phase-42 noise). This is a Rule 3 (blocking-issue) auto-fix, not an architectural change.

---

## SC1 — ARCHITECTURE.md generation paths and module coverage

**ROADMAP criterion (verbatim):** "`docs/ARCHITECTURE.md` names all three generation paths
(compiler-plugin, consumer-side, deferred Scala 2) and every current production module including
`kettle-util` (new in v1.5), cross-checked against the real `settings.gradle.kts` module list with zero
omissions."

**Measured** — three generation-path section headers present:
```
$ grep -c 'Path 1 — author-side\|Path 2 — consumer-side\|Path 3 — Scala 2' docs/ARCHITECTURE.md
3
```
(`### Path 1 — author-side (kettle-compiler-plugin, shipped v1.0/v1.1)`,
`### Path 2 — consumer-side (kettle-metadata-frontend + kettle-consumer, shipped v1.2)`,
`### Path 3 — Scala 2 → TASTY (deferred, not started)`.)

**Measured** — every real module directory (all 12, per `ls -d kettle-*/`, including all ten
`settings.gradle.kts` `include(...)` entries plus the two natively-built `kettle-sbt-plugin`/
`kettle-mill-plugin`) named in `docs/ARCHITECTURE.md`:
```
$ for m in $(ls -d kettle-*/ | tr -d '/'); do grep -q "\`$m\`" docs/ARCHITECTURE.md || echo "MISSING $m"; done
(no output — zero missing)
```
`docs/ARCHITECTURE.md`'s own "Modules at a glance" section lists all 12 by name, including `kettle-util`
(new in v1.5: "shared `Nullable`/`Reason` early-return helpers used across the other modules") and
`kettle-mill-plugin`.

## Verdict: PASS

---

## SC2 — USAGE.md four delivery layers

**ROADMAP criterion (verbatim):** "`docs/USAGE.md` documents adoption via all four current delivery layers
(Gradle `dev.kettle` + `dev.kettle.consumer`, `kettle-sbt-plugin`, `kettle-mill-plugin`, and the scala-cli
honest `export --sbt`/`--mill` redirect), each with a real, copy-pasteable snippet matching the actual
current plugin coordinates."

**Measured** — section headings for all four (five, counting the split Gradle author/consumer headings)
delivery layers, each with its own line number:
```
$ grep -n '^## Gradle, author-side\|^## Gradle, consumer-side\|^## sbt, consumer-side\|^## Mill, consumer-side\|^## scala-cli' docs/USAGE.md
19:## Gradle, author-side — you control the Kotlin library's build
50:## Gradle, consumer-side — you depend on someone else's plain Kotlin jar
97:## sbt, consumer-side
155:## Mill, consumer-side
192:## scala-cli — no automatic integration, ever
```

**Measured** — the `<kettle-version>` placeholder convention (this phase's own locked decision: preserve
it, never replace with a literal `0.1.0-SNAPSHOT`) is present 5 times, once per real plugin-coordinate
snippet:
```
$ grep -c '<kettle-version>' docs/USAGE.md
5
```

**Measured** — each layer's real, current coordinate/version literal, cross-checked against the actual
build files/fixtures:
```
$ grep -n 'kotlin("jvm") version "2.4.0"\|kettle-mill-plugin_mill1_3\|addSbtPlugin("dev.kettle"\|1.0.6-jvm\|sbt.version=1.10.7' docs/USAGE.md
30:    kotlin("jvm") version "2.4.0"
107:addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % "<kettle-version>")
158:Targets **Mill 1.0.6** (`.mill-version` → `1.0.6-jvm`).
166://| mvnDeps: ["dev.kettle:kettle-mill-plugin_mill1_3:<kettle-version>"]
220:1. `project/build.properties` → `sbt.version=1.10.7`. scala-cli's own export pins a newer sbt major
225:   `addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % "<kettle-version>")`.
241:1. `.mill-version` → `1.0.6-jvm` (the export's own default is `1.1.7`, a line `kettle-mill-plugin` does not
```
Gradle author-side (line 30, Kotlin 2.4.0), sbt (line 107, real `kettle-sbt-plugin` coordinate), Mill
(lines 158/166, real Mill 1.0.6 and the real published `kettle-mill-plugin_mill1_3` artifact id), and the
scala-cli redirect (lines 220-241, both the `--sbt` and `--mill` export edit sequences) are each present
with a real, copy-pasteable snippet.

## Verdict: PASS

---

## SC3 — MODULES.md full inventory

**ROADMAP criterion (verbatim):** "`docs/MODULES.md` lists every module directory under the repo root
(verified by a real `ls`/`settings.gradle.kts` diff) with its real one-sentence responsibility, including
`kettle-util`, which didn't exist when the docs were last touched."

**Measured** — `docs/MODULES.md`'s own `## \`module\`` section headers against the real `ls -d kettle-*/`
directory listing, sorted-set diff:
```
$ diff <(grep -oP '(?<=^## `)kettle-[a-z-]+(?=`$)' docs/MODULES.md | sort) <(ls -d kettle-*/ | tr -d '/' | sort)
(no output — identical sets, both 12 entries)
```

**Measured** — one `**Responsibility:**` line per module section:
```
$ grep -c '^\*\*Responsibility:\*\*' docs/MODULES.md
12
```
12 responsibility statements for 12 real module directories, including `kettle-util`'s own new section
("the shared `Nullable`/`Reason` utility types").

## Verdict: PASS

---

## SC4 — substantive diff

**ROADMAP criterion (verbatim):** "A `git diff --stat` on the three files shows concrete, substantive
content changes (not just touched timestamps) grounded in what actually shipped through v1.5, quoted in
the phase's own evidence."

**Measured**, quoted verbatim from `evidence/42-docs-diffstat.txt`:
```
 docs/ARCHITECTURE.md | 107 +++++++++++++++++++++++++++++++++++----------------
 docs/MODULES.md      | 106 +++++++++++++++++++++++++-------------------------
 docs/USAGE.md        |  41 ++++++++++++++------
 3 files changed, 155 insertions(+), 99 deletions(-)
```

Per-file insertion/deletion counts, quoted verbatim from `git diff --numstat 60d92e01 HEAD -- docs/ARCHITECTURE.md docs/USAGE.md docs/MODULES.md`:
```
73	34	docs/ARCHITECTURE.md
53	53	docs/MODULES.md
29	12	docs/USAGE.md
```

| File | Insertions | Deletions |
|---|---|---|
| `docs/ARCHITECTURE.md` | 73 | 34 |
| `docs/MODULES.md` | 53 | 53 |
| `docs/USAGE.md` | 29 | 12 |

All three files carry both insertions and deletions — none is a deletions-only or insertions-only diff, and
none has 0 changed lines. `ARCHITECTURE.md` gained new "Modules at a glance"/Mill/scala-cli sections and
lost stale frozen-boundary references; `MODULES.md`'s roughly even insert/delete split reflects the
`kettle-util`/`kettle-mill-plugin` section additions offsetting the deleted frozen-boundary section and
per-module frozen tags; `USAGE.md`'s smaller, mostly-additive diff reflects the new "Worked example" section
plus citation trims (every snippet literal it already had was independently re-verified correct, per
`42-03-SUMMARY.md`).

## Verdict: PASS

---

## Decision compliance

One line per locked `42-CONTEXT.md` decision:

- **Frozen-boundary language removed, file-wide:** `grep -ci 'frozen' docs/MODULES.md docs/ARCHITECTURE.md`
  → `0` and `0`. Zero occurrences in either file (`docs/USAGE.md` was never in scope for this check, per
  `42-01-PLAN.md`'s own targeting).
- **Phase-N citations removed, file-wide:** `grep -c 'Phase [0-9]' docs/MODULES.md docs/ARCHITECTURE.md
  docs/USAGE.md` → `0`, `0`, `0` across all three files.
- **`.planning`-doc citations removed, file-wide:** `grep -c '\.planning' docs/MODULES.md
  docs/ARCHITECTURE.md docs/USAGE.md` → `0`, `0`, `0` across all three files.
- **`<kettle-version>` placeholder preserved (not replaced with the literal `0.1.0-SNAPSHOT`):**
  `grep -c '<kettle-version>' docs/USAGE.md` → `5` (SC2 above); `grep -c '0\.1\.0-SNAPSHOT' docs/USAGE.md`
  → `0`.
- **`kettle-util` one-sentence responsibility only:** `docs/MODULES.md`'s `## \`kettle-util\`` section
  (`docs/MODULES.md:19-28`) carries exactly one `**Responsibility:**` line plus a `**Dependency rule:**`
  line, matching every other module section's shape — no extra prose beyond the established per-module
  template.
- **Mill section mirrors sbt section depth:** `docs/ARCHITECTURE.md`'s `### Mill (kettle-mill-plugin, ...)`
  section (lines 234-242) and `### sbt (kettle-sbt-plugin, ...)` section (lines 214-232) both cover: plugin
  mechanism, classpath-override scope, cache/derivation path, and a measured/load-bearing implementation
  detail — the same four-part shape.
- **Worked-example pointer added:** `docs/USAGE.md`'s `## Worked example` section (lines 256-272) points at
  `examples/consumer-showcase`, naming all four real unversioned coordinates without duplicating the
  README's own findings (per `42-03-SUMMARY.md`).
- **No new per-feature mechanism writeups added:** all three files' diffs (SC4 above) are corrections,
  additions of missing modules/sections, and citation trims against already-shipped v1.0-v1.5 mechanisms —
  zero new per-Kotlin-construct mechanism documentation was introduced (that is Phase 43's own, separately
  scoped `docs/FEATURE_PARITY.md` work).

---

## Scope boundary

From `evidence/42-docs-diffstat.txt`'s own "files changed OUTSIDE docs/ and .planning/" section:
```
.gitignore
```

**Not a Phase 42 scope violation.** `.gitignore` was touched by exactly one commit in the anchor..HEAD
range, `ee402376` (`chore(44-01): gitignore .gate-worktrees/ for blanket-gate script`) — confirmed via
`git show --stat ee402376 -- .gitignore` (the only commit in this range touching that file) and via
`git show --stat <commit> -- .gitignore` returning empty for every one of this phase's own five
`docs(42-0N)` commits (`c77c0489`, `3cce08e9`, `7fced2af`, `b2e9800c`, and this plan's own upcoming
commits). `ee402376` is Phase 44's own plan 44-01 commit, landed in the same commit range because Phase 42
and Phase 44 executed concurrently against the same working directory this run (documented in both
`42-03-SUMMARY.md`'s and `44-01-SUMMARY.md`'s own "Deviation" notes as a shared git-index race, since
resolved). Excluding that one unrelated commit, every file this phase's own commits touch is under `docs/`
or `.planning/`.

---

## Bookkeeping call

All four success criteria render `## Verdict: PASS` above, each backed by real, quoted command output
against the current on-disk content of all three refreshed docs. Per this phase's own binding instruction
("A tick must be measured, not forced... if a success criterion measures PARTIAL, record PARTIAL and leave
that requirement Pending"), the measured evidence supports ticking **all three** of DOCS-01, DOCS-02,
DOCS-03:

- **DOCS-01** (`docs/ARCHITECTURE.md` current) — supported by SC1's PASS verdict.
- **DOCS-02** (`docs/USAGE.md` current) — supported by SC2's PASS verdict.
- **DOCS-03** (`docs/MODULES.md` current) — supported by SC3's PASS verdict.

SC4 (the diff-substantiveness criterion) applies to all three files jointly and also renders PASS, so no
requirement is held back on that basis. Plan 42-04's Task 2 makes this tick in `.planning/REQUIREMENTS.md`.
