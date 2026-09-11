package dev.kettle.emitter

import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * **KNOWN-GAP PIN — NOT a passing acceptance test of `class Sorter<T : Comparable<T>>`.**
 *
 * `CLASS_LEVEL_APPLIED_FBOUND` (`kettle-model`'s [dev.kettle.model.intermediate.UnsupportedFeature]):
 * `class Sorter<T : Comparable<T>>` — a CLASS-level type parameter `T` whose own upper bound is an
 * APPLIED type (`Comparable<T>`) that self-references the SAME type parameter. Follows
 * `IntersectionBoundShapeAcceptanceTest`'s own idiom in this directory: a hand-built [Scala3SourceUnit],
 * emitted directly via the real [Scala3TastyEmitter], read back by a real [ScalaOracle] compile — no
 * fixture jar, no `kettle-testkit` dependency, and (deliberately) NO `KotlinToScala3Mapper` involvement:
 * the mapper's own `CLASS_LEVEL_APPLIED_FBOUND` refuse guard (`KotlinToScala3Mapper.kt`) lives one layer
 * ABOVE this emitter-level test and is out of scope here, exactly like `FBoundGroundTruthTest`'s own class
 * KDoc documents for its sibling native-shape measurement.
 *
 * **What Phase 34.1's fix (A1FIX-01) actually delivers for this shape, and what it does NOT.** Pre-fix,
 * referencing `Sorter` at all crashed real dotc immediately while UNPICKLING with the literal
 * `scala.MatchError: 162` — `classLevelTypeParam`'s `TYPEBOUNDS` hi-slot wrote the tree-reader tag 162
 * where dotc's semantic reader (`readType()`, used for a class-level `TYPEBOUNDS`'s own lo/hi) expects
 * 161. 34.1-02's fix corrects exactly that tag selection, and MEASURABLY removes the `MatchError: 162`
 * for this shape too (`assertFalse` below). But the class-level bound's own inner `T` argument (the `T`
 * inside `Comparable<T>`) is a SELF-reference to the very type parameter being defined, and
 * `typeRef`'s existing class-type-param-reference form (`TYPEREF <T> -> THIS -> TYPEREF <owner>$ ->
 * TERMREFpkg <pkg>`, an owner-QUALIFIED BY-NAME chain) requires dotc to fully resolve `Sorter`'s own
 * symbol while still completing `Sorter`'s own type-parameter bound -- a genuine, previously-MASKED
 * completion cycle (masked because the old MatchError:162 crashed the reader before this resolution step
 * was ever reached). Real dotc's OWN native encoding for this exact self-reference instead uses
 * `TYPEREFsymbol` (an ADDRESS-based reference into `Sorter`'s own not-yet-fully-defined symbol, no by-name
 * lookup needed -- measured by `FBoundGroundTruthTest.NATIVE_CLASS_FBOUND_TYPEPARAM_TAGS`), which Kettle's
 * pickler has no writer for at all (`grep -rn TYPEREFsymbol kettle-tasty-emitter/src/main` -- absent, per
 * invariant 1's "no address back-references" policy, which this ONE self-referential position genuinely
 * needs an exception to, exactly like 08-06's `TYPEREFdirect` method-type-parameter exception already
 * documents in [dev.kettle.emitter.pickle.Scala3TreePickler]'s own class KDoc). Building that writer is
 * explicitly OUT OF SCOPE for Phase 34.1 (34.1-CONTEXT.md item 4; 34.1-RESEARCH.md's own
 * "Known-gap pin pattern: Sorter" section) -- this test exists to PROVE the tag-confusion crash is gone
 * for this shape while PINNING, with real captured evidence, that the construct still does not work, now
 * for a DIFFERENT, previously-masked reason. Routed forward as a v1.5 candidate by name
 * (`.planning/research/unsupported-construct-triage.md`'s `CLASS_LEVEL_APPLIED_FBOUND` entry / the A1
 * bucket).
 *
 * **FLIP THIS TEST when the gap is eventually closed** (a `TYPEREFsymbol`+prefix writer for a class-level
 * type parameter's own self-referencing bound lands): invert `assertFalse(result.success, ...)` to
 * `assertTrue`, delete the `Cyclic reference`/`unrollDefs` [assertTrue] below, and consider promoting this
 * shape into `FBoundAcceptanceTest`'s real-mapper-path coverage (`kettle-compiler-plugin`) instead of
 * leaving it as an emitter-only pin.
 */
class A1ClassLevelFBoundShapeAcceptanceTest {
    @Test
    fun `class Sorter of T bounded by Comparable of T no longer crashes with MatchError 162, but still fails to fully resolve`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            final class NumC extends java.lang.Comparable[NumC] {
              def compareTo(o: NumC): Int = 0
            }

            object UseSorter {
              def widen(s: kettle.a1fbound.Sorter[NumC]): kettle.a1fbound.Sorter[NumC] = s
            }
            """.trimIndent()
        val result =
            ScalaOracle.compile(
                mapOf("UseSorter.scala" to consumer),
                tmp.resolve("out"),
                extraClasspath = listOf(dep),
            )

        // Printed (not written to a recorder -- this emitter-level test has no kettle-testkit evidence
        // dependency, unlike A1FixtureProofTest/Http4kConsumerProofTest) so the real captured diagnostic is
        // always visible in the Gradle run's own console output, which this plan's own evidence file
        // (evidence/34.1-02-sorter-known-gap-scala-3.8.4.txt) is transcribed from verbatim.
        println("[A1ClassLevelFBoundShapeAcceptanceTest] real compiler output:\n$result")

        // The ORIGINAL A1 crash is GONE -- this is what 34.1-02's fix actually delivers for this shape.
        assertFalse(
            result.output.contains("scala.MatchError: 162"),
            "expected the original A1 scala.MatchError: 162 to be ABSENT after 34.1-02's tag-selection " +
                "fix -- but it is still present:\n" + result.output,
        )
        // The construct still does NOT work -- this is a KNOWN-GAP PIN, not a passing acceptance test.
        assertFalse(
            result.success,
            "expected class Sorter<T : Comparable<T>> to STILL fail (for a DIFFERENT reason than " +
                "MatchError: 162 -- see this class's own KDoc) -- but it unexpectedly compiled:\n" +
                result.output,
        )
        // ...and it fails for a DIFFERENT, previously-MASKED reason: the self-reference needs a
        // TYPEREFsymbol+prefix writer that does not exist yet.
        assertTrue(
            result.output.contains("Cyclic reference") || result.output.contains("unrollDefs"),
            "expected the NEW, previously-masked failure to mention a cyclic-reference-while-unpickling " +
                "diagnostic (\"Cyclic reference\" or \"unrollDefs\") -- got a different diagnostic; if this " +
                "genuinely differs, STOP and report rather than broadening this matcher:\n" + result.output,
        )
    }

    private fun writeUnit(tmp: Path): Path {
        val outDir = tmp.resolve("dep")
        Scala3TastyEmitter().writeTo(SORTER_UNIT, outDir, createRootClassFile = true)
        return outDir
    }

    private companion object {
        const val PKG = "kettle.a1fbound"

        // class Sorter<T : Comparable<T>>(value: T) -- CLASS_LEVEL_APPLIED_FBOUND's own canonical shape,
        // matching FBoundGroundTruthTest's NATIVE_SORTER_SOURCE (`class Sorter[T <: Comparable[T]](val
        // value: T)`).
        private val T_SELF_BOUND =
            Scala3TypeParam(
                "T",
                upperBound =
                    Scala3TypeRef(
                        packageName = "java.lang",
                        simpleName = "Comparable",
                        typeArguments = listOf(Scala3TypeRef.typeParam("T")),
                    ),
            )

        val SORTER_UNIT =
            Scala3SourceUnit(
                PKG,
                "Sorter",
                classDef =
                    Scala3ClassDef(
                        packageName = PKG,
                        simpleName = "Sorter",
                        typeParams = listOf(T_SELF_BOUND),
                        classParent = Scala3TypeRef.OBJECT,
                        ctorParams = listOf(Scala3Param("value", Scala3TypeRef.typeParam("T"))),
                    ),
            )
    }
}
