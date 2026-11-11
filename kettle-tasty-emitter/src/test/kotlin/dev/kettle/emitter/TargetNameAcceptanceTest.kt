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
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proves the TASTY half of the `@targetName` gap closure, real-`dotc`-round-trip, over
 * Kettle-written TASTY: two same-erasure vararg overloads (`merge(String*)` / `merge(Integer*)`) on one
 * `$package` facade, each carrying a distinct `@targetName` per
 * [dev.kettle.emitter.VarargOverloadDisambiguation]/[dev.kettle.emitter.pickle.Scala3TreePickler], compile
 * clean under real `dotc -Werror` on BOTH matrix legs, with `T*` call syntax on both, resolved by argument
 * type to two distinct real JVM names -- the exact shape previously measured against real scalac TASTY,
 * now reproduced end to end against KETTLE-written TASTY.
 *
 * Execution is deliberately NOT asserted here: no real kotlinc host class exists for a hand-built unit, so
 * there is nothing to link against at runtime. The runtime-backing half (the half that makes the facade's
 * real forwarder method actually be named what this TASTY now says) is proven separately.
 */
class TargetNameAcceptanceTest {
    @Test
    fun `two colliding vararg overloads compile under real dotc -Werror and resolve to two distinct real names`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write([MERGE], tmp.resolve("dep"))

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
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        withClue(
            "real dotc rejected two @targetName-disambiguated vararg overloads:\n" + ok.output,
        ) {
            ok.success.shouldBeTrue()
        }

        val refs = ClassFileFacts.referencesFrom(ok.outDir, "kettle/emitted/")
        val seqDescriptor = "(Lscala/collection/immutable/Seq;)I"
        withClue(
            $$"expected a call site referencing merge$vararg$String$$seqDescriptor, refs were: $$refs",
        ) {
            refs.shouldExist {
                it.kind == RefKind.METHOD && it.name == $$"merge$vararg$String" &&
                    it.descriptor == seqDescriptor
            }
        }
        withClue(
            $$"expected a call site referencing merge$vararg$Integer$$seqDescriptor, refs were: $$refs",
        ) {
            refs.shouldExist {
                it.kind == RefKind.METHOD && it.name == $$"merge$vararg$Integer" &&
                    it.descriptor == seqDescriptor
            }
        }
        refs.filter { it.name == "merge" }.shouldBeEmpty()
    }

    companion {
        val PKG = NES("kettle.emitted")

        val MERGE = Scala3SourceUnit(
            packageName = PKG,
            rootName = NES($$"Merge$package"),
            objectDef = Scala3ObjectDef(
                packageName = PKG,
                simpleName = NES($$"Merge$package"),
                isSynthetic = true,
                methods = [
                    Scala3DefDef(
                        name = NES("merge"),
                        returnType = Scala3TypeRef.INT,
                        params = [
                            Scala3Param(NES("parts"), Scala3TypeRef.array(Scala3TypeRef.STRING), isVararg = true),
                        ],
                    ),
                    Scala3DefDef(
                        name = NES("merge"),
                        returnType = Scala3TypeRef.INT,
                        params = [
                            Scala3Param(NES("parts"), Scala3TypeRef.array(Scala3TypeRef.INTEGER), isVararg = true),
                        ],
                    ),
                ],
            ),
        )
    }
}
