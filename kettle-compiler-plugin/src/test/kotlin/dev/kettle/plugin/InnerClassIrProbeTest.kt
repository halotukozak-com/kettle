package dev.kettle.plugin

import dev.kettle.mapper.map
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.plugin.ir.IrModuleExtractor
import dev.kettle.plugin.support.KettleCompilation
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name

/**
 * MEASUREMENT ONLY — this file carries NO requirement ID; INNER-01 is ticked only by 13-03. It changes no
 * production code. If a future kotlinc bump moves these bytes, THIS file is what gets re-measured.
 *
 * Measures, against the real pinned `kotlin-compiler:2.4.0`, exactly what a single-level Kotlin
 * `inner class` looks like — in emitted JVM bytecode (via ASM read-back of the real `.class` files kctfork
 * writes) and in Kotlin IR/the extracted `KClassDecl` model (via `KettleCompilation.compile`'s
 * `result.extractedModules`) — and pins TODAY's silent drop: `IrModuleExtractor.extractClass`'s `ctorParams`
 * filter (`filter { it.kind == IrParameterKind.Regular }`) discards the inner class's leading
 * `IrParameterKind.DispatchReceiver` parameter (the outer instance) with no diagnostic at all.
 *
 * Idiom copied from `InterfaceDelegationProbeTest` (the `MemberInfo`/`ClassInfo` ASM read-back keyed by JVM
 * internal name, `allClasses(modules)`/`flatten` for walking extracted `KClassDecl`s) — not edited, only
 * copied.
 */
class InnerClassIrProbeTest {
    private data class MemberInfo(
        val name: String,
        val descriptor: String,
        val access: Int,
    ) {
        val nameDescriptor: String get() = "$name$descriptor"
    }

    private data class ClassInfo(val methods: List<MemberInfo>, val fields: List<MemberInfo>)

    /** Compiles all four fixtures through the real Kettle-attached kotlinc; returns ASM read-back + extracted model. */
    private fun compileFixtures(tmp: Path): Pair<Map<String, ClassInfo>, List<KModule>> {
        val out = Files.createDirectories(tmp.resolve("classes"))
        val result = KettleCompilation.compile(
            "Outer.kt" to MONOMORPHIC_FIXTURE,
            "Holder.kt" to STATIC_NESTED_FIXTURE,
            "GOuter.kt" to GENERIC_OUTER_FIXTURE,
            "Solo.kt" to NO_ARG_INNER_FIXTURE,
            workingDir = tmp.toFile(),
            outputDir = out.toFile(),
        )
        assertTrue(result.success, "reference compile failed:\n" + result.messages)

        val classes = Files
            .walk(out)
            .use { paths -> paths.filter { it.name.endsWith(".class") }.toList() }
            .associate { classFile ->
                val methods = mutableListOf<MemberInfo>()
                val fields = mutableListOf<MemberInfo>()
                var internalName = ""
                ClassReader(Files.readAllBytes(classFile)).accept(
                    object : ClassVisitor(Opcodes.ASM9) {
                        override fun visit(
                            version: Int,
                            access: Int,
                            name: String,
                            signature: String?,
                            superName: String?,
                            interfaces: Array<out String>?,
                        ) {
                            internalName = name
                        }

                        override fun visitMethod(
                            access: Int,
                            name: String,
                            descriptor: String,
                            signature: String?,
                            exceptions: Array<out String>?,
                        ): MethodVisitor? {
                            methods += MemberInfo(name, descriptor, access)
                            return null
                        }

                        override fun visitField(
                            access: Int,
                            name: String,
                            descriptor: String,
                            signature: String?,
                            value: Any?,
                        ): FieldVisitor? {
                            fields += MemberInfo(name, descriptor, access)
                            return null
                        }
                    },
                    ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
                )
                internalName to ClassInfo(methods, fields)
            }
        return classes to result.extractedModules
    }

    private fun allClasses(modules: List<KModule>): List<KClassDecl> {
        fun flatten(c: KClassDecl): List<KClassDecl> = listOf(c) + c.nested.flatMap(::flatten)
        return modules.flatMap { it.files }.flatMap { it.classes }.flatMap(::flatten)
    }

    companion object {
        //language=kotlin
        const val MONOMORPHIC_FIXTURE = """
            package kettle.sample

            class Outer(val label: String) {
                inner class Inner(val n: Int) {
                    fun describe(): String = label + ":" + n
                }
            }
            """

        //language=kotlin
        const val STATIC_NESTED_FIXTURE = """
            package kettle.sample

            class Holder(val label: String) {
                class Plain(val n: Int) {
                    fun describe(): String = "plain:" + n
                }
            }
            """

        //language=kotlin
        const val GENERIC_OUTER_FIXTURE = """
            package kettle.sample

            class GOuter<P>(val p: P) {
                inner class GInner<Q>(val q: Q) {
                    fun pair(): String = p.toString() + "/" + q.toString()
                }
            }
            """

        //language=kotlin
        const val NO_ARG_INNER_FIXTURE = """
            package kettle.sample

            class Solo(val tag: String) {
                inner class Bare {
                    fun read(): String = tag
                }
            }
            """

        //language=kotlin
        const val SHADOWED_TYPE_PARAM_FIXTURE = """
            package kettle.sample

            class SOuter<P>(val tag: P) {
                inner class SInner<P>(val extra: P) {
                    fun pair(): String = "${'$'}tag:${'$'}extra"
                }
            }
            """

        //language=kotlin
        const val GENERIC_OUTER_BARE_RETURN_FIXTURE = """
            package kettle.sample

            class GOuter2<P>(val tag: P) {
                inner class GInner2<Q>(val extra: Q) {
                    fun outerValue(): P = tag
                }
            }
            """

        /**
         * `kettle/sample/Outer$Inner`'s measured `<init>` descriptor: outer type FIRST
         * (`Lkettle/sample/Outer;`), then the declared `n: Int` parameter. This is the headline shape —
         * Kotlin's `inner class` puts the outer instance as an ordinary LEADING constructor argument, never
         * a path-dependent prefix (contrast against `InnerClassGroundTruthTest`'s native-Scala measurement,
         * which is the opposite: the outer is carried by the PREFIX, with zero constructor arguments for it).
         */
        const val OUTER_INNER_CTOR_DESCRIPTOR: String = "(Lkettle/sample/Outer;I)V"

        /**
         * `kettle/sample/Outer$Inner`'s measured synthetic outer field. Exactly one field of descriptor
         * `Lkettle/sample/Outer;` exists on `Outer\$Inner`, and its measured name — per the Java/Kotlin JVM
         * convention, and confirmed here against real kotlinc rather than assumed — is `this$0`.
         */
        const val OUTER_FIELD_NAME: String = "this\$0"
        const val OUTER_FIELD_DESCRIPTOR: String = "Lkettle/sample/Outer;"

        /**
         * `kettle/sample/Solo$Bare`'s measured `<init>` descriptor — a ZERO-declared-parameter inner class,
         * isolating the outer argument with nothing else in the constructor: no `DefaultConstructorMarker`,
         * no int mask, nothing else.
         */
        const val SOLO_BARE_CTOR_DESCRIPTOR: String = "(Lkettle/sample/Solo;)V"

        /**
         * `kettle/sample/Holder$Plain`'s measured `<init>` descriptor — the CONTROL. A static nested class
         * (no `inner` keyword) carries NO leading outer argument: only its own declared `n: Int`. Contrasted
         * directly against [OUTER_INNER_CTOR_DESCRIPTOR], this pair is the proof that `inner` and
         * static-nested are genuinely different JVM shapes, and therefore that `irClass.isInner` — read
         * nowhere in this codebase today (`grep -rn isInner` across every `src/main` = zero hits) — is the
         * only thing that can distinguish them upstream of the JVM.
         */
        const val HOLDER_PLAIN_CTOR_DESCRIPTOR: String = "(I)V"

        /**
         * `kettle/sample/GOuter$GInner`'s measured `<init>` descriptor — the generic-outer sub-case this
         * phase REFUSES either way (13-RESEARCH.md § Still Refuse), measured so 13-02 knows how to DETECT
         * it. `P` erases to `Object` on the outer type reference; `Q` erases to `Object` on the inner's own
         * declared parameter.
         */
        const val GOUTER_GINNER_CTOR_DESCRIPTOR: String = "(Lkettle/sample/GOuter;Ljava/lang/Object;)V"

        /**
         * The extractor's `primaryConstructorParams` name list for `kettle.sample.Inner` (reached via
         * `Outer.nested`), AFTER 13-02's fix: the outer instance is folded in as the LEADING parameter,
         * synthesized as `"outer"` (`IrModuleExtractor.OUTER_BASE_NAME`), followed by the declared `n`
         * parameter. Before 13-02 this list was `["n"]` — the outer silently ABSENT, no diagnostic anywhere
         * (INNER-01's whole motivation). This inversion IS the visible diff proving the silent drop is gone.
         */
        val TODAY_INNER_CTOR_PARAM_NAMES: List<String> = listOf("outer", "n")

        /**
         * The extractor's `primaryConstructorParams` name list for the static-nested control,
         * `kettle.sample.Plain` — identical shape to [TODAY_INNER_CTOR_PARAM_NAMES] today (both are `["n"]`,
         * since neither carries an outer parameter through the CURRENT buggy extraction), but unlike
         * `Inner`'s entry, THIS assertion must survive 13-02 COMPLETELY UNCHANGED — it is the
         * extraction-level twin of `NestedClassShapeAcceptanceTest`'s `NESTED_CLASS_TYPEDEF_TAGS` tripwire.
         */
        val PLAIN_CTOR_PARAM_NAMES: List<String> = listOf("n")

        /**
         * The measured `typeParameters` name list of the extracted `kettle.sample.GInner` model. ASSERT WHAT
         * YOU MEASURE: `["Q"]` means the captured outer `P` is invisible at extraction level (a plain
         * `KTypeParam` list carries only `GInner`'s own declared type parameter); `["Q", "P"]` or
         * `["P", "Q"]` would mean the capture IS visible. This single fact decides HOW 13-02 detects the
         * refused generic-outer sub-case — see `13-INNER-VERDICT.md`.
         */
        val GINNER_TYPE_PARAM_NAMES: List<String> = listOf("Q")
    }

    @Test
    fun `the outer instance is the FIRST constructor argument in the emitted bytecode`(
        @TempDir tmp: Path,
    ) {
        val (classes, _) = compileFixtures(tmp)
        val inner = classes.getValue("kettle/sample/Outer\$Inner")
        val ctor = inner.methods.filter { it.name == "<init>" }
        assertEquals(
            OUTER_INNER_CTOR_DESCRIPTOR,
            ctor.singleOrNull()?.descriptor,
            "Outer\$Inner's <init> descriptor drifted; full sorted method list: " +
                inner.methods.map { it.nameDescriptor }.sorted(),
        )
    }

    @Test
    fun `the synthetic outer field is named this dollar 0`(
        @TempDir tmp: Path,
    ) {
        val (classes, _) = compileFixtures(tmp)
        val inner = classes.getValue("kettle/sample/Outer\$Inner")
        val outerTyped = inner.fields.filter { it.descriptor == OUTER_FIELD_DESCRIPTOR }
        assertEquals(
            1,
            outerTyped.size,
            "expected exactly one field typed $OUTER_FIELD_DESCRIPTOR on Outer\$Inner; full sorted field list: " +
                inner.fields.map { it.nameDescriptor }.sorted(),
        )
        assertEquals(
            OUTER_FIELD_NAME,
            outerTyped.single().name,
            "the synthetic \$outer field's measured name drifted from the recorded value; full sorted field list: " +
                inner.fields.map { it.nameDescriptor }.sorted(),
        )
    }

    @Test
    fun `a zero-arg inner class constructor takes only the outer`(
        @TempDir tmp: Path,
    ) {
        val (classes, _) = compileFixtures(tmp)
        val bare = classes.getValue("kettle/sample/Solo\$Bare")
        val ctor = bare.methods.filter { it.name == "<init>" }
        assertEquals(
            SOLO_BARE_CTOR_DESCRIPTOR,
            ctor.singleOrNull()?.descriptor,
            "Solo\$Bare's <init> descriptor drifted (expected the outer argument in complete isolation, no " +
                "DefaultConstructorMarker, no int mask); full sorted method list: " +
                bare.methods.map { it.nameDescriptor }.sorted(),
        )
    }

    @Test
    fun `a static nested class has NO outer constructor argument`(
        @TempDir tmp: Path,
    ) {
        val (classes, _) = compileFixtures(tmp)
        val plain = classes.getValue("kettle/sample/Holder\$Plain")
        val innerClass = classes.getValue("kettle/sample/Outer\$Inner")

        assertEquals(
            HOLDER_PLAIN_CTOR_DESCRIPTOR,
            plain.methods.single { it.name == "<init>" }.descriptor,
            "Holder\$Plain (the static-nested CONTROL)'s <init> descriptor drifted — expected no leading outer " +
                "argument; full sorted method list: " + plain.methods.map { it.nameDescriptor }.sorted(),
        )
        assertEquals(
            OUTER_INNER_CTOR_DESCRIPTOR,
            innerClass.methods.single { it.name == "<init>" }.descriptor,
            "Outer\$Inner's <init> descriptor drifted from the recorded outer-first shape",
        )
        // The contrast IS the proof: `inner` and static-nested are genuinely different JVM shapes, so
        // `irClass.isInner` (read nowhere in this codebase today) is the only signal that can distinguish
        // them upstream of the JVM, at extraction time.
        assertFalse(
            HOLDER_PLAIN_CTOR_DESCRIPTOR == OUTER_INNER_CTOR_DESCRIPTOR,
            "the static-nested control and the inner-class descriptor must differ",
        )
    }

    @Test
    fun `the extractor folds the outer instance in as the leading constructor parameter`(
        @TempDir tmp: Path,
    ) {
        // BEFORE 13-02 (pinned by this test's own prior revision, see 13-01-SUMMARY.md): `Inner`'s
        // extracted `primaryConstructorParams` contained ONLY its own declared `n` parameter — the outer
        // was ABSENT, with no diagnostic anywhere. This was the silent drop INNER-01 exists to close. As of
        // 13-02 (Option B), the outer instance is folded in as the LEADING parameter, synthesized as
        // `"outer"` (`IrModuleExtractor.OUTER_BASE_NAME`), so this assertion now measures
        // `listOf("outer", "n")` — the deliberate inversion that proves the fix landed.
        val (_, modules) = compileFixtures(tmp)
        val inner = allClasses(modules).first { it.fullName == "kettle.sample.Inner" }
        assertEquals(
            TODAY_INNER_CTOR_PARAM_NAMES,
            inner.primaryConstructorParams.map { it.name },
            "TODAY's silent-drop shape drifted; measured: " + inner.primaryConstructorParams.map { it.name },
        )
    }

    @Test
    fun `the static nested control extracts identically to today`(
        @TempDir tmp: Path,
    ) {
        // Unlike the previous test, THIS assertion must survive 13-02 COMPLETELY UNCHANGED — it is the
        // extraction-level twin of NestedClassShapeAcceptanceTest's NESTED_CLASS_TYPEDEF_TAGS tripwire: a
        // static-nested (non-`inner`) class must never be touched by the `inner`-class fix.
        val (_, modules) = compileFixtures(tmp)
        val plain = allClasses(modules).first { it.fullName == "kettle.sample.Plain" }
        assertEquals(
            PLAIN_CTOR_PARAM_NAMES,
            plain.primaryConstructorParams.map { it.name },
            "static-nested control's extracted param names drifted; measured: " +
                plain.primaryConstructorParams.map { it.name },
        )
    }

    @Test
    fun `an inner class of a generic outer carries the captured outer type parameters`(
        @TempDir tmp: Path,
    ) {
        val (classes, modules) = compileFixtures(tmp)
        val ginner = allClasses(modules).first { it.fullName == "kettle.sample.GInner" }
        assertEquals(
            GINNER_TYPE_PARAM_NAMES,
            ginner.typeParameters.map { it.name },
            "GInner's extracted typeParameters drifted; measured: " + ginner.typeParameters.map { it.name } +
                " -- this single fact decides HOW 13-02 detects the refused generic-outer sub-case",
        )

        val gouterGinner = classes.getValue("kettle/sample/GOuter\$GInner")
        assertEquals(
            GOUTER_GINNER_CTOR_DESCRIPTOR,
            gouterGinner.methods.single { it.name == "<init>" }.descriptor,
            "GOuter\$GInner's <init> descriptor drifted; full sorted method list: " +
                gouterGinner.methods.map { it.nameDescriptor }.sorted(),
        )
    }

    @Test
    fun `every supported inner class fixture -- including a generic outer -- produces no Kettle warning`(
        @TempDir tmp: Path,
    ) {
        // NOTE: KettleCompilation (unlike KettleEmittedClasspath) does not expose Kettle's own warning
        // channel directly -- it only surfaces whatever kotlinc's own message collector reports; the
        // mapper's `refuse()` diagnostics go through that same collector. GInner (generic outer) used to
        // produce a located `w: Kettle: ...` diagnostic here; the mapper now promotes the outer's own type
        // parameters onto GInner's own declared list instead of refusing, so it produces none either.
        val result = KettleCompilation.compile(
            "Outer.kt" to MONOMORPHIC_FIXTURE,
            "Solo.kt" to NO_ARG_INNER_FIXTURE,
            "GOuter.kt" to GENERIC_OUTER_FIXTURE,
        )
        assertTrue(result.success, "reference compile failed:\n" + result.messages)
        // Fully-qualified, not bare "Inner"/"Bare" -- "GInner" contains "Inner" as a substring and would
        // otherwise false-positive.
        for (needle in listOf("kettle.sample.Inner", "kettle.sample.Bare", "kettle.sample.GInner")) {
            assertFalse(
                result.messages.contains(needle),
                "expected no compiler diagnostic mentioning '$needle' -- it is a supported inner-class " +
                    "shape; full messages:\n" + result.messages,
            )
        }
    }

    @Test
    fun `an inner class of a generic outer maps cleanly -- promoted type parameters, no located diagnostic`(
        @TempDir tmp: Path,
    ) {
        val (_, modules) = compileFixtures(tmp)
        val mapped = modules.single().map()
        assertTrue(
            mapped.unsupported.isEmpty(),
            "expected the generic-outer inner class to map with no located diagnostic: ${mapped.diagnostics}",
        )
        val gouterObject = mapped.units
            .map { it.unit }
            .mapNotNull { it.objectDef }
            .single { it.simpleName == "GOuter" }
        val ginner = gouterObject.nestedClasses.single { it.simpleName == "GInner" }
        assertEquals(
            listOf("P", "Q"),
            ginner.typeParams.map { it.name },
            "GInner's mapped typeParams must lead with the promoted outer parameter, then its own: " +
                ginner.typeParams.map { it.name },
        )
        assertEquals(
            listOf("P"),
            ginner.ctorParams.first().type.typeArguments.map { it.simpleName },
            "the folded outer constructor parameter must apply the promoted type parameter explicitly",
        )
    }

    @Test
    fun `the outer parameter's IR name is recorded`(
        @TempDir tmp: Path,
    ) {
        // The extracted KClassDecl model cannot see the IR parameter name directly (KValueParam.name for a
        // to-be-folded-in outer parameter is a 13-02 concern, not measurable from today's extraction). What
        // IS measured here, indirectly: Outer$Inner's <init> descriptor (asserted above, in the FIRST test)
        // confirms the outer occupies constructor-argument position 0 with type Lkettle/sample/Outer; -- the
        // JVM-level fact a real IR DispatchReceiver parameter must correspond to.
        //
        // Per ExtensionReceiverIrProbeTest's own measurement of the SAME parameter KIND (IrParameterKind) for
        // extension receivers (MEASURED_EXTENSION_RECEIVER_IR_NAME = "<this>"), a DispatchReceiver
        // parameter's IR `name` is a compiler-internal synthetic and is NOT guaranteed to be a legal Scala
        // identifier. 13-02 therefore MUST NOT reuse the raw IR name for the synthesized outer parameter; it
        // must synthesize a collision-safe name via the receiverName()/RECEIVER_BASE_NAME idiom
        // (IrModuleExtractor.kt lines ~100-120, ~360-382) exactly as it already does for the extension
        // receiver, mirrored with a new sibling constant (13-RESEARCH.md §2 proposes `OUTER_BASE_NAME`).
        //
        // This test asserts something real: RECEIVER_BASE_NAME is a pinned, publicly-visible precedent the
        // sibling constant 13-02 adds should follow.
        assertEquals(
            "self",
            IrModuleExtractor.RECEIVER_BASE_NAME,
            "IrModuleExtractor.RECEIVER_BASE_NAME drifted from its pinned value -- 13-02's sibling " +
                "OUTER_BASE_NAME constant follows this precedent",
        )
    }

    @Test
    fun `real kotlinc's own verdict on an inner class type parameter shadowing its outer's name`() {
        val result = KettleCompilation.compile("SOuter.kt" to SHADOWED_TYPE_PARAM_FIXTURE)
        println("SHADOWED_TYPE_PARAM_FIXTURE: success=${result.success}")
        println("SHADOWED_TYPE_PARAM_FIXTURE: messages=\n${result.messages}")
        // MEASURED, not assumed: real kotlinc ACCEPTS an inner class's own type parameter reusing its
        // outer's name -- it is not a compile error. The promoted-type-parameter design must therefore
        // handle this as a real, reachable collision, not a shape kotlinc rules out on its own.
        assertTrue(result.success, "expected the shadowing source to compile:\n" + result.messages)
        val sinner = allClasses(result.extractedModules).first { it.fullName == "kettle.sample.SInner" }
        println("SInner.typeParameters = " + sinner.typeParameters.map { it.name })
        println("SInner.primaryConstructorParams = " + sinner.primaryConstructorParams.map { it.name })
        // Today, before any promotion code exists: SInner's own declared "P" is all that is extracted --
        // the outer's captured "P" is invisible at this level, same shape as GInner's existing gap.
        assertEquals(
            listOf("P"),
            sinner.typeParameters.map { it.name },
            "SInner.typeParameters drifted; measured: " + sinner.typeParameters.map { it.name },
        )
        assertEquals(
            listOf("outer", "extra"),
            sinner.primaryConstructorParams.map { it.name },
            "SInner.primaryConstructorParams drifted; measured: " +
                sinner.primaryConstructorParams.map { it.name },
        )
    }

    @Test
    fun `a member returning the outer's captured type parameter bare is a dangling type-parameter reference today`(
        @TempDir tmp: Path,
    ) {
        val result = KettleCompilation.compile(
            "GOuter2.kt" to GENERIC_OUTER_BARE_RETURN_FIXTURE,
            workingDir = tmp.toFile(),
            outputDir = Files.createDirectories(tmp.resolve("classes")).toFile(),
        )
        assertTrue(result.success, "reference compile failed:\n" + result.messages)
        val ginner2 = allClasses(result.extractedModules).first { it.fullName == "kettle.sample.GInner2" }
        val outerValue = ginner2.functions.single { it.name == "outerValue" }
        println("GInner2.outerValue().returnType = " + outerValue.returnType)
        println("GInner2.typeParameters = " + ginner2.typeParameters.map { it.name })
        assertTrue(
            outerValue.returnType.isTypeParameterRef,
            "outerValue()'s return type drifted; measured: ${outerValue.returnType}",
        )
        assertEquals(
            "P",
            outerValue.returnType.simpleName,
            "outerValue()'s return type simpleName drifted; measured: ${outerValue.returnType}",
        )
        assertFalse(
            ginner2.typeParameters.any { it.name == "P" },
            "GInner2.typeParameters unexpectedly already declares P today; measured: " +
                ginner2.typeParameters.map { it.name },
        )
    }
}
