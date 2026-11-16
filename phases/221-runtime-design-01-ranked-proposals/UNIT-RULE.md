# Unit mapping rule in derived signatures

Source: investigation subagent report (2026-11-16); the file it meant to write never reached disk, so this is rewritten from its
report. Re-checked by the orchestrator: `Scala3TypeMapping.kt:50` (`"kotlin.Unit" to Scala3TypeRef.UNIT`) and the pin
`Scala3TypeMappingTest.kt:45` (`"kotlin.Unit" to "scala.Unit"`) exist. The other line references and the probe results below are the
agent's and were not re-run here.

## Rule

There is no position dependence. In derived TASTy, `kotlin.Unit` becomes `scala.Unit` everywhere, including type arguments and
`Function0`/`Function1` returns (`Scala3TypeMapping.kt:50`, `toScala3` around :355-397). A `suspend` function gets
`Continuation[scala.Unit]` (`FunctionMapping.kt:484`).

## Measured (16 scalac probes on a derived fixture, `:kettle-testkit:test --tests '*UnitRuleProbeTest*'`, probes since deleted)

| Case | Scala type seen by the caller |
| --- | --- |
| parameter `() -> Unit`, field, return type, `Function1<T, Unit>`, plain `: Unit` | `scala.Unit` |
| `Box<Unit>`, `List<Unit>` | `scala.Unit` as the type argument |
| `kotlin.Unit` written by the caller in those positions | rejected |
| `() => kotlin.Unit.INSTANCE` where the expected result is `Unit` | compiles (value discarded) |

## Consequences

* The mapping is a deliberate builtin, pinned by a test, so `()` works against derived signatures; ktor-server lambdas rely on it.
* mockk needs `kotlin.Unit.INSTANCE` because `MockKDsl.INSTANCE` is the JVM classfile surface, whose signatures say `kotlin.Unit`.
  Why mockk is consumed through the classfile was not investigated.
* A consumer-side `given Conversion[Unit, kotlin.Unit]` is therefore needed only for classfile-read signatures, not for derived ones.

## Unverified

Java-origin generics; the given against real classfile-read signatures; whether `scalaUnitValueToKotlin` applies against the real stdlib;
the `BoxedUnit.UNIT` versus `kotlin.Unit` runtime risk for Kotlin callers where `T = Unit`.
