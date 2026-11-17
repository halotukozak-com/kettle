---
phase: 187
plan: 02
requirements: [REFAC3-03]
completed: 2026-11-17
---
# Plan 187-02 summary: replacements
- PR https://github.com/halotukozak-com/kettle/pull/138 (commit e66d31e52): `toHexString()` in 9 sites (DerivedJarCache, 2 testFixtures, 6 tests) and `DigestOutputStream`+`transferTo` in `DerivedJarCache.contentHash`; the `differs` helpers stay.
- Verified: compile of kettle-consumer-support, kettle-util (incl. testFixtures), kettle-consumer, kettle-gradle-plugin, kettle-tasty-emitter, kettle-testkit (all BUILD SUCCESSFUL); scoped tests DerivedJarCacheTest, OwnerChainPickleStabilityTest, PermittedSubclassesDisagreementTest pass.
- NOT run: javap-parity.py and test-counts.py compare (187-02-PARITY.txt not created; bytecode of contentHash legitimately changes, covered by known-vector test instead). Deviation: one PR for all modules at the caller's request instead of one per module.
