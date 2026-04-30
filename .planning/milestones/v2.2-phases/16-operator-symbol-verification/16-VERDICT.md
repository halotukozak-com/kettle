<!-- BRANCH: bug -->
# Phase 16 Verdict: Operator Symbol Emission on Inline Class Members

**Decided:** 2026-04-19
**Requirements addressed:** SYM-01 (diagnostic), SYM-02 (decision)

## Diagnostic Data

Diagnostic source: `plugin/src/test/scala/kotlininterop/OperatorSymbolDiagnosticTest.scala`
Run: `sbt "plugin/testOnly kotlininterop.OperatorSymbolDiagnosticTest"`

```
=== OPERATOR SYMBOL DIAGNOSTIC (Phase 16 SYM-01) ===
family                    | total | isOp=true | isOp=false | sample names
----------------------------------------------------------------------------------------------------
kotlin/UByte              |    26 |         0 |         26 | compareTo-7apg3OU, compareTo-xj2QHRw, compareTo-WZ4Q5Ns
kotlin/UInt               |    26 |         0 |         26 | compareTo-7apg3OU, compareTo-xj2QHRw, compareTo-WZ4Q5Ns
kotlin/ULong              |    26 |         0 |         26 | compareTo-7apg3OU, compareTo-xj2QHRw, compareTo-WZ4Q5Ns
kotlin/UShort             |    26 |         0 |         26 | compareTo-7apg3OU, compareTo-xj2QHRw, compareTo-WZ4Q5Ns
kotlin/time/Duration      |     9 |         0 |          9 | unaryMinus-UwyO8pc, plus-LRDsOJo, minus-LRDsOJo
other                     |    13 |         0 |         13 | get-w2LRezQ, set-VurrAj0, get-pVg5ArA

Grand total: 126 mangled-operator candidates, 0 with isOperator=true (0.0%)
VERDICT HINT: bug likely — isOperator flag not propagated for mangled inline class members
=== END DIAGNOSTIC ===
```

Positive control: `POSITIVE CONTROL: package-level operator functions DO have isOperator=true` PASSED with 63/63 ratio.

Positive control in generated output: `example/target/scala-3.8.3/src_managed/main/kotlin-interop/kotlinx_datetime_extensions.scala` contains `def +` at lines 64, 70, 106, 108, 112 (verified during research). This path is unaffected — only the inline-class-member path is in question.

## Verdict

**Verdict: BUG**

Rationale: The diagnostic proves `isOperator = false` for 126/126 mangled inline class member functions across all 5 tested families (UInt, ULong, UByte, UShort, Duration) and 13 in the "other" category, while the positive control confirms MetadataReader CAN set the flag correctly on the package-level path (63/63 package-level `plus` functions have `isOperator=true`). Inspection of `plugin/src/main/scala/kotlininterop/MetadataReader.scala` lines 167-189 confirms `KotlinExtensionFunction` is constructed WITHOUT passing `isOperator`, `isInfix`, `isInline`, `typeParameters`, or `isDeprecated` — all flags default to `false`/`Nil`/`None`. The package-level path at lines 249-273 explicitly sets these fields. This is a structural omission in the inline class member extraction branch.

Root cause location: `plugin/src/main/scala/kotlininterop/MetadataReader.scala`, `extractAll` -> `kmClass.getFunctions` branch, `memberFns` construction (lines ~167-189).

Fix strategy: Populate `isOperator = Attributes.isOperator(fn)`, `isInfix = Attributes.isInfix(fn)`, `isInline = Attributes.isInline(fn)` on the `KotlinExtensionFunction` literal. Do NOT widen the CodeGenerator guard — the emission layer correctly trusts the metadata layer (per CONTEXT.md "Fix strategy").

Actions (Task 3b):
- RED: add a failing grep-based test asserting `def +` appears in the generated output for a non-relay inline class receiver
- GREEN: patch MetadataReader lines 167-189 to pass the Attributes flags through
- Add MetadataReaderTest unit assertion (scan real kotlin-stdlib)
- Confirm the failing test now passes
- Rerun OperatorSymbolDiagnosticTest — expect grand total isOperator=true to flip from 0% to ~100%

Note on relay suppression: Duration, UInt, ULong, UByte, UShort all go through the relay path in WrapperGenerator. Even after the MetadataReader fix correctly propagates `isOperator=true`, the relay path at `WrapperGenerator.scala:355` suppresses symbol emission (`// Named method only — symbolic aliases (+, -, etc.) conflict with Int/Long built-ins`). Therefore the grep-based integration test (Task 3b Step 1) cannot use Duration/UInt/etc. as the target file. The MetadataReader fix still matters for correctness (isInfix, isInline, isDeprecated are also missing), and the unit test in MetadataReaderTest is the correct SYM-03 verification vehicle for the isOperator flag fix.

## Next Steps

Task 3b (bug branch) executed. MetadataReader fix + unit test + grep-based integration test (where a non-relay target exists) applied. If no non-relay inline class with affected operators exists in the generated output, SYM-03 closes via MetadataReaderTest unit test only.
