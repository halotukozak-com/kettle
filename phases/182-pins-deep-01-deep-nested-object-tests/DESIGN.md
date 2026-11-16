# Phase 182 design: deep nested-object tests

Measured on one local machine, standalone nested object chain. Attribution by in-process stack sampling at depth 4000.

| depth | pickle ms | pickle bytes | allFor ms |
|---|---|---|---|
| 250 | 98 | 393,474 | 27 |
| 500 | 88 | 1,536,980 | 11 |
| 1000 | 420 | 6,075,601 | 61 |
| 2000 | 1,682 | 24,151,992 | 630 |
| 4000 | 10,094 | 96,308,626 | 4,954 |

- Bytes grow 4x per doubling (about 6*d^2): every nested object spells its full owner chain. Inherent.
- Time grew 6x (pickle) and 8x (allFor) per doubling, one polynomial degree above the output.
- The cubic term is `Scala3TreePickler.ownerReference` (the ownerModuleTypeRef / qualifier chain, a buffer concatenation at every level), not `concatPicked` / `lengthFramedPicked` (already a rope). For allFor it is `JvmErasure.internalNameOf` (string concatenation per level in the `Nested` branch).
- Depth 20000 cannot fit regardless of copying: the pickle is about 2.4 GB (past the 2 GiB ByteArray limit) and the spec name strings about 2.8 GB.

Decision (locked): do both the fix (one pass over the owner chain into a single buffer; StringBuilder in `internalNameOf`) and a reduced depth (4000) with growth-ratio assertions on bytes and name length. After the fix: pickle at 4000 589 ms (was 10,094), allFor 142 ms (was 4,954); bytes unchanged, pinned by SHA-256 stability test.

Residual: `dottedName` showed a small share at depth 4000 after the fix; untouched.
