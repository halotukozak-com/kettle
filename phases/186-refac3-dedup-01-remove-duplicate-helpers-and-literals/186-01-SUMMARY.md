# 186-01 Summary

Removed 23 redundant `jvmOwnerIsStatic = true` constructor arguments (22 in RuntimeBackingSpecTest.kt, 1 in VarargOverloadDisambiguationTest.kt:482). 5 matches remain (copy overrides, ModuleMapping, one comment). PR halotukozak-com/kettle#127 (branch refactor/drop-redundant-owner-static-args).

Proof: per-testcase compare exit 0 (145 cases); javap parity differences=2 (constructor-call default-bitmask constants only), ACCEPTED in 186-01-PARITY.txt. ktlintCheck passes. CI pending when written.
