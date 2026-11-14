# 165-01 summary

- Link checker and tests already existed in `.planning/tools/` (reused, not rewritten); tests pass (`python3 -I -m unittest discover`), checker on `docs` + `README.md`: ok, 16 files, 97 links (90 before the edits, 7 new links all resolve).
- README-FACTS.md written against the post-split docs paths (17 mapped rows, all grep keys verified; 1 STALE version literal: Gradle 9.6.1 vs wrapper 9.9.1).
- Added missing facts to docs (branch `docs/readme-facts`, commit "docs: record toolchain pins, build commands, test tiers and the Arrow validation"): toolchain pins table, no-version-ranges rule and "Running the build" in `docs/contributing/version-configuration.md`; verification tiers in `docs/contributing/modules.md`; "Real-world validation" in `docs/COMPATIBILITY.md`.
- Deviation: branch is based on `origin/docs/split-user-guide-and-internals` because PR #60 is not merged.
- Deviation: Gradle row says 9.9.1 (wrapper), not the stale 9.6.1 from the old README.
- No planning identifiers added to docs (only pre-existing `SIP-54` match in an unrelated line).
