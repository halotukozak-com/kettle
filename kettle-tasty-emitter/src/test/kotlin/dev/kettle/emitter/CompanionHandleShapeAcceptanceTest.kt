package dev.kettle.emitter

import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodInsnNode
import java.nio.file.Files
import java.nio.file.Path

/**
 * Hand-built-model-through-real-dotc proof that a Kotlin companion referenced by its own `Companion` name
 * is represented by declaring, inside the owner's Scala companion object, a member-less nested class named
 * after the companion PLUS a `val` of that nested type. Both the value position (`Witness.Companion` as an
 * argument) and the type position (`Witness.Companion` as a parameter type) resolve through the SAME
 * declaration; a negative control proves today's shape (no handle) genuinely fails the same way the real
 * `WsMessage.Companion` crash does. A fourth test measures why the "redirect to the owner's module type"
 * alternative cannot match kotlinc's real descriptor.
 */
class CompanionHandleShapeAcceptanceTest {
    @Test
    fun `a companion handle declared as a nested class plus a val compiles a cross-unit consumer`(
        @TempDir tmp: Path,
    ) {
        val depA = writeWitnessUnit(tmp, WITNESS_OBJECT_WITH_HANDLE, "dep-a")
        val depB = writeUserUnit(tmp, "dep-b")
        val ok = ScalaOracle.compile(
            mapOf("P.scala" to CONSUMER_SOURCE),
            tmp.resolve("out1"),
            extraClasspath = [depA, depB],
            options = ["-Werror"],
        )
        assertTrue(ok.success, "scalac rejected the cross-unit companion-handle consumer:\n" + ok.output)
        assertTrue(ok.output.isBlank(), "expected zero warnings, got:\n" + ok.output)
    }

    @Test
    fun `the consumer erases the companion handle to the real kotlinc companion class`(
        @TempDir tmp: Path,
    ) {
        val depA = writeWitnessUnit(tmp, WITNESS_OBJECT_WITH_HANDLE, "dep-a")
        val depB = writeUserUnit(tmp, "dep-b")
        val outDir = tmp.resolve("out2")
        val ok = ScalaOracle.compile(
            mapOf("P.scala" to CONSUMER_SOURCE),
            outDir,
            extraClasspath = [depA, depB],
            options = ["-Werror"],
        )
        assertTrue(ok.success, "scalac rejected the cross-unit companion-handle consumer:\n" + ok.output)

        val insns = methodInsns(outDir.resolve("kettle/consumer/P\$.class"))
        println("CompanionHandleShapeAcceptanceTest collected method-insn set: $insns")

        assertTrue(
            insns.contains(
                "kettle/emitted/companionref/WitnessUser.take" +
                    "(Lkettle/emitted/companionref/Witness\$Companion;)Ljava/lang/String;",
            ),
            "expected the companion-typed take overload, got: $insns",
        )
        assertTrue(
            insns.contains("kettle/emitted/companionref/WitnessUser.take(Ljava/lang/String;)Ljava/lang/String;"),
            "expected the String-typed take overload, got: $insns",
        )
        assertTrue(
            insns.any {
                it.endsWith(".Companion()Lkettle/emitted/companionref/Witness\$Companion;") &&
                    it.startsWith("kettle/emitted/companionref/Witness\$.")
            },
            "expected a Companion()Lkettle/emitted/companionref/Witness\$Companion; call owned by " +
                "kettle/emitted/companionref/Witness\$, got: $insns",
        )
    }

    @Test
    fun `without the handle the same consumer fails on the Companion reference`(
        @TempDir tmp: Path,
    ) {
        val depA = writeWitnessUnit(tmp, WITNESS_OBJECT_TODAY, "dep-a")
        val depB = writeUserUnit(tmp, "dep-b")
        val ok = ScalaOracle.compile(
            mapOf("P.scala" to CONSUMER_SOURCE),
            tmp.resolve("out3"),
            extraClasspath = [depA, depB],
            options = ["-Werror"],
        )
        println("CompanionHandleShapeAcceptanceTest today's-shape compiler output:\n" + ok.output)
        assertFalse(ok.success, "expected today's shape (no handle) to fail on the Companion reference")
        assertTrue(
            ok.output.contains("Companion"),
            "expected the diagnostic to mention Companion, got:\n" + ok.output,
        )
    }

    @Test
    fun `a module-typed parameter erases to the module class, not the kotlinc companion class`(
        @TempDir tmp: Path,
    ) {
        //language=Scala
        val source = """
            package kettle.consumer

            object W

            class B {
              def take(c: W.type): String = "b"
            }
        """.trimIndent()
        val outDir = tmp.resolve("out4")
        val ok = ScalaOracle.compile(mapOf("B.scala" to source), outDir, options = ["-Werror"])
        assertTrue(ok.success, "scalac rejected the plain module-typed-parameter probe:\n" + ok.output)

        val node = ClassNode()
        ClassReader(Files.readAllBytes(outDir.resolve("kettle/consumer/B.class"))).accept(node, 0)
        val take = node.methods.first { it.name == "take" }
        println("CompanionHandleShapeAcceptanceTest candidate-B erasure: ${take.desc}")
        assertTrue(
            take.desc == "(Lkettle/consumer/W\$;)Ljava/lang/String;",
            "expected a module-typed parameter to erase to the module class, got: ${take.desc}",
        )
    }

    private fun methodInsns(classFile: Path): Set<String> {
        val node = ClassNode()
        ClassReader(Files.readAllBytes(classFile)).accept(node, 0)
        val insns = mutableSetOf<String>()
        for (method in node.methods) {
            var insn = method.instructions.first
            while (insn != null) {
                if (insn is MethodInsnNode) {
                    insns += "${insn.owner}.${insn.name}${insn.desc}"
                }
                insn = insn.next
            }
        }
        return insns
    }

    private fun writeWitnessUnit(
        tmp: Path,
        objectDef: Scala3ObjectDef,
        dirName: String
    ): Path {
        val outDir = tmp.resolve(dirName)
        Scala3TastyEmitter().writeTo(
            Scala3SourceUnit(PKG, Name("Witness"), WITNESS_CLASS, objectDef),
            outDir,
            createRootClassFile = true,
        )
        return outDir
    }

    private fun writeUserUnit(tmp: Path, dirName: String): Path {
        val outDir = tmp.resolve(dirName)
        Scala3TastyEmitter().writeTo(
            Scala3SourceUnit(PKG, Name("WitnessUser"), USER_CLASS, null),
            outDir,
            createRootClassFile = true,
        )
        return outDir
    }

    companion {
        val PKG = Name("kettle.emitted.companionref")

        val WITNESS = Scala3TypeRef(PKG, Name("Witness"))
        val HANDLE = Scala3TypeRef(null, Name("Companion"), owner = WITNESS)

        val WITNESS_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = Name("Witness"),
            classParent = Scala3TypeRef.OBJECT,
            ctorParams = [Scala3Param(Name("id"), Scala3TypeRef.INT)],
        )

        val HANDLE_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = Name("Companion"),
            classParent = Scala3TypeRef.OBJECT,
            owner = WITNESS,
        )

        val WITNESS_OBJECT_WITH_HANDLE = Scala3ObjectDef(
            packageName = PKG,
            simpleName = Name("Witness"),
            methods = [Scala3DefDef(Name("tag"), Scala3TypeRef.STRING, params = [])],
            values = [Scala3ValDef(Name("Companion"), HANDLE)],
            nestedClasses = [HANDLE_CLASS],
        )

        // Today's real mapper output shape: no handle declaration at all.
        val WITNESS_OBJECT_TODAY = Scala3ObjectDef(
            packageName = PKG,
            simpleName = Name("Witness"),
            methods = [Scala3DefDef(Name("tag"), Scala3TypeRef.STRING, params = [])],
        )

        val USER_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = Name("WitnessUser"),
            classParent = Scala3TypeRef.OBJECT,
            methods = [
                Scala3DefDef(Name("take"), Scala3TypeRef.STRING, params = [Scala3Param(Name("c"), HANDLE)]),
                Scala3DefDef(
                    Name("take"),
                    Scala3TypeRef.STRING,
                    params = [Scala3Param(Name("s"), Scala3TypeRef.STRING)],
                ),
            ],
        )

        //language=Scala
        val CONSUMER_SOURCE = """
            package kettle.consumer

            object P {
              def viaType(u: kettle.emitted.companionref.WitnessUser, c: kettle.emitted.companionref.Witness.Companion): String = u.take(c)
              def viaValue(u: kettle.emitted.companionref.WitnessUser): String = u.take(kettle.emitted.companionref.Witness.Companion)
              def viaSibling(u: kettle.emitted.companionref.WitnessUser): String = u.take("s")
              def member(): String = kettle.emitted.companionref.Witness.tag()
            }
        """.trimIndent()
    }
}
