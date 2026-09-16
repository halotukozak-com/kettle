package dev.kettle.emitter

import dev.kettle.emitter.support.EmittedDependency
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.testkit.RefKind
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proves the TASTY half of VARARG-01's `@targetName` gap closure, real-`dotc`-round-trip, over
 * Kettle-written TASTY: two same-erasure vararg overloads (`merge(String*)` / `merge(Integer*)`) on one
 * `$package` facade, each carrying a distinct `@targetName` per
 * [dev.kettle.emitter.VarargOverloadDisambiguation]/[dev.kettle.emitter.pickle.Scala3TreePickler], compile
 * clean under real `dotc -Werror` on BOTH matrix legs, with `T*` call syntax on both, resolved by argument
 * type to two distinct real JVM names -- the exact shape plan 40-08's spike measured against real scalac
 * TASTY, now reproduced end to end against KETTLE-written TASTY.
 *
 * Execution is deliberately NOT asserted here: no real kotlinc host class exists for a hand-built unit, so
 * there is nothing to link against at runtime. Plan 40-10 owns the execution rung (the runtime-backing half
 * that makes the facade's real forwarder method actually be named what this TASTY now says).
 */
class TargetNameAcceptanceTest {
    @Test
    fun `two colliding vararg overloads compile under real dotc -Werror and resolve to two distinct real names`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write(listOf(MERGE), tmp.resolve("dep"))

        val ok = ScalaOracle.compile(
            mapOf(
                "C.scala" to
                    //language=Scala
                    """
                    package kettle.consumer

                    import kettle.emitted.*

                    object C {
                      def a(): Int = merge("x", "y")
                      def b(): Int = merge(Integer.valueOf(1))
                    }
                    """.trimIndent(),
            ),
            tmp.resolve("out"),
            extraClasspath = listOf(dep),
            options = listOf("-Werror"),
        )
        assertTrue(ok.success, "real dotc rejected two @targetName-disambiguated vararg overloads:\n" + ok.output)

        val refs = ClassFileFacts.referencesFrom(ok.outDir, "kettle/emitted/")
        val seqDescriptor = "(Lscala/collection/immutable/Seq;)I"
        assertTrue(
            refs.any { it.kind == RefKind.METHOD && it.name == "merge\$vararg\$String" && it.descriptor == seqDescriptor },
            "expected a call site referencing merge\$vararg\$String$seqDescriptor, refs were: $refs",
        )
        assertTrue(
            refs.any { it.kind == RefKind.METHOD && it.name == "merge\$vararg\$Integer" && it.descriptor == seqDescriptor },
            "expected a call site referencing merge\$vararg\$Integer$seqDescriptor, refs were: $refs",
        )
        assertFalse(
            refs.any { it.name == "merge" },
            "no call site should ever reference the bare, ambiguous 'merge' name: $refs",
        )
    }

    private companion object {
        const val PKG = "kettle.emitted"
        val STRING_ELEMENT: Scala3TypeRef = Scala3TypeRef.STRING
        val INTEGER_ELEMENT: Scala3TypeRef = Scala3TypeRef("java.lang", "Integer")

        val MERGE = Scala3SourceUnit(
            packageName = PKG,
            rootName = $$"Merge$package",
            objectDef = Scala3ObjectDef(
                packageName = PKG,
                simpleName = $$"Merge$package",
                isSynthetic = true,
                methods = listOf(
                    Scala3DefDef(
                        name = "merge",
                        returnType = Scala3TypeRef.INT,
                        params = listOf(
                            Scala3Param("parts", Scala3TypeRef.array(STRING_ELEMENT), isVararg = true),
                        ),
                    ),
                    Scala3DefDef(
                        name = "merge",
                        returnType = Scala3TypeRef.INT,
                        params = listOf(
                            Scala3Param("parts", Scala3TypeRef.array(INTEGER_ELEMENT), isVararg = true),
                        ),
                    ),
                ),
            ),
        )
    }
}
