package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.support.EmittedDependency
import halotukozak.kettle.emitter.testing.shouldCompile
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.testkit.ClassFileFacts
import halotukozak.kettle.testkit.RefKind
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proves the TASTY half of the `@targetName` gap closure, real-`dotc`-round-trip, over
 * Kettle-written TASTY: two same-erasure vararg overloads (`merge(String*)` / `merge(Integer*)`) on one
 * `$package` facade, each carrying a distinct `@targetName` per
 * [halotukozak.kettle.emitter.VarargOverloadDisambiguation]/[halotukozak.kettle.emitter.pickle.Scala3TreePickler], compile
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
        ok.shouldCompile()

        val refs = ClassFileFacts.referencesFrom(ok.outDir, NES("kettle/emitted/"))
        val seqDescriptor = "(Lscala/collection/immutable/Seq;)I"
        refs.shouldExist {
            it.kind == RefKind.METHOD && it.name == NES($$"merge$vararg$String") &&
                it.descriptor == Descriptor(seqDescriptor)
        }
        refs.shouldExist {
            it.kind == RefKind.METHOD && it.name == NES($$"merge$vararg$Integer") &&
                it.descriptor == Descriptor(seqDescriptor)
        }
        refs.filter { it.name == NES("merge") }.shouldBeEmpty()
    }

    companion {
        val PKG = NES("kettle.emitted")

        val MERGE = Scala3ObjectUnit(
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
