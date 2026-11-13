# Phase 157 Plan 02 Addendum (2026-11-13)

User decision: the same history rewrite also (a) maps the three old author emails (proton.me, avsystem.com, kozak.bart.miej@gmail.com) to `Bartłomiej Kozak <halotukozak@gmail.com>` via `git filter-repo --mailmap` (157-tools/mailmap; master and planning rewrites), and (b) purges all `*.class` paths (68 unique, none at HEAD) from master history.

Changed: 157-tools/rewrite.sh (mailmap on both rewrites, `--path-glob '*.class'` on master), 157-tools/verify.sh (no old emails, no `*.class` in any ref, master count 1900..2400, 20 tags, planning-ref check ignores remotes), new 157-tools/mailmap.

Rehearsal on fresh scratch clone, local bare origin: verify.sh RED on unrewritten clone, GREEN after. Counts: master 4707 -> 2171 total (2168 on master), planning 2962 (unchanged by the addendum), .git 34M -> 11M master / 24M planning, 68 class paths -> 0, 20 tags kept, remaining identities only halotukozak@gmail.com, GitHub, renovate[bot]. Class purge changed neither commit counts nor size noticeably.

Open for 157-03: tag `backup-pre-purge-157` in the source mirror gets rewritten and pushed by `--tags`; exclude it. `--remote` must point at an existing bare repo. Details in 157-REHEARSAL.md.
