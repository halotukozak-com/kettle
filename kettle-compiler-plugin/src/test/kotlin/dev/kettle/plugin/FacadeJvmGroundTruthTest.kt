package dev.kettle.plugin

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
 * MEASUREMENT test, against the real pinned kotlinc 2.4.0 — changes NO production code.
 *
 * 08-05's `INVOKESTATIC`/`INVOKEVIRTUAL` forwarding bodies name the JVM classes and method/field descriptors
 * this test freezes LITERALLY. If a future kotlinc upgrade changes any of the facade-naming or
 * extension-function-descriptor conventions measured here, this test must fail loudly in CI — a silently
 * wrong facade name would otherwise only surface as a runtime `NoClassDefFoundError`, which no typecheck
 * catches.
 *
 * Mirrors `ExtensionGroundTruthTest`'s (06-03) and `KettleClassFileWriter`'s existing convention: measure
 * once against a real compiler, freeze the result as a named `companion object` constant with a KDoc line
 * naming the fixture it came from and the plan that consumes it. Where a measurement contradicts
 * `08-02-PLAN.md`'s `<measured_expectations>`, THIS MEASUREMENT is the fact of record.
 *
 * The single most load-bearing case here is [MULTIFILE_FACADE_CLASS_NAME]: real `arrow/core/Either.kt`
 * opens with `@file:JvmMultifileClass` + `@file:JvmName("EitherKt")`, the one shape a naive `<FileBase>Kt`
 * derivation gets wrong, and the one Kettle will hit on its very first real Arrow extension function.
 */
class FacadeJvmGroundTruthTest {
    /** One class's declared members, read back from real, kotlinc-emitted bytecode via ASM. */
    private data class ClassMembers(
        val methods: List<String>,
        val fields: List<String>,
        val staticMethods: List<String>,
    )

    /**
     * Compiles [sources] with the real Kettle-attached kotlinc, asserts success, then reads back EVERY
     * `.class` file kotlinc wrote under [tmp]'s output directory with ASM (`SKIP_CODE or SKIP_DEBUG or
     * SKIP_FRAMES`, the same idiom `ClassFileEditor.declaredMembersOf` uses), keyed by '/'-separated
     * internal class name.
     */
    private fun compiledMembers(
        tmp: Path,
        vararg sources: Pair<String, String>,
    ): Map<String, ClassMembers> {
        val out = Files.createDirectories(tmp.resolve("classes"))
        val result =
            KettleCompilation.compile(
                *sources,
                workingDir = tmp.toFile(),
                outputDir = out.toFile(),
            )
        assertTrue(result.success, "reference compile failed:\n" + result.messages)

        return Files
            .walk(out)
            .use { paths -> paths.filter { it.name.endsWith(".class") }.toList() }
            .associate { classFile ->
                val methods = mutableListOf<String>()
                val fields = mutableListOf<String>()
                val staticMethods = mutableListOf<String>()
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
                            val entry = "$name $descriptor"
                            methods += entry
                            if (access and Opcodes.ACC_STATIC != 0) staticMethods += entry
                            return null
                        }

                        override fun visitField(
                            access: Int,
                            name: String,
                            descriptor: String,
                            signature: String?,
                            value: Any?,
                        ): FieldVisitor? {
                            fields += "$name $descriptor"
                            return null
                        }
                    },
                    ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
                )
                internalName to ClassMembers(methods, fields, staticMethods)
            }
    }

    companion object {
        /** `Tops.kt`'s facade class name — plain `<FileBase>Kt` derivation, no `@file:JvmName`. */
        const val PLAIN_FACADE_CLASS_NAME: String = "kettle/sample/TopsKt"

        /** `fun greet(name: String): String` on the plain facade — `greet`'s measured static descriptor. */
        const val PLAIN_FACADE_GREET_MEMBER: String = "greet (Ljava/lang/String;)Ljava/lang/String;"

        /** `Tops.kt` with `@file:JvmName("Custom")` — renames the facade away from `TopsKt`. */
        const val JVMNAME_FACADE_CLASS_NAME: String = "kettle/sample/Custom"

        /**
         * `@file:JvmMultifileClass` + `@file:JvmName("EitherKt")` across `EitherA.kt`/`EitherB.kt` — the
         * facade class that carries the PUBLIC STATIC forwarders. Real `arrow/core/Either.kt` opens with
         * exactly this shape; 08-05's `INVOKESTATIC` forwarding bodies must target THIS class, not a part
         * class, for a Kotlin extension function mapped from Arrow's own `Either.kt`.
         */
        const val MULTIFILE_FACADE_CLASS_NAME: String = "kettle/sample/EitherKt"

        /** The two multifile-facade functions' measured static descriptors, both landing on [MULTIFILE_FACADE_CLASS_NAME]. */
        val MULTIFILE_FACADE_STATIC_MEMBERS: List<String> =
            listOf("alpha ()Ljava/lang/String;", "beta ()Ljava/lang/String;")

        /**
         * Prefix of the part-class names kotlinc emits alongside [MULTIFILE_FACADE_CLASS_NAME] — one part
         * class per source file, each carrying the actual method body the facade forwards to.
         */
        const val MULTIFILE_PART_CLASS_NAME_PREFIX: String = "kettle/sample/EitherKt__"

        /**
         * The full observed part-class name list for the two-file multifile fixture, frozen for the record.
         *
         * **MEASUREMENT CONTRADICTS 08-02-PLAN.md's `<measured_expectations>`.** The plan expected
         * `EitherKt__EitherA`/`EitherKt__EitherB` (facade prefix + bare file base name); real kotlinc 2.4.0
         * appends a trailing `Kt` to each file's base name too, exactly like the plain-facade case — the
         * measured names are `EitherKt__EitherAKt`/`EitherKt__EitherBKt`. 08-05's forwarding bodies must
         * target these exact, `Kt`-suffixed part-class names.
         */
        val MULTIFILE_PART_CLASS_NAMES: List<String> =
            listOf("kettle/sample/EitherKt__EitherAKt", "kettle/sample/EitherKt__EitherBKt")

        /** `Ext.kt`'s facade class name — an extension function's receiver class plays no part in facade naming. */
        const val EXTENSION_FACADE_CLASS_NAME: String = "kettle/sample/ExtKt"

        /** `fun String.shout(): String` — the receiver (`String`) is parameter 0 of the static method. */
        const val EXTENSION_NO_ARG_MEMBER: String = "shout (Ljava/lang/String;)Ljava/lang/String;"

        /** `fun String.repeatTimes(n: Int): String` — receiver stays parameter 0; own params follow it. */
        const val EXTENSION_ONE_ARG_MEMBER: String = "repeatTimes (Ljava/lang/String;I)Ljava/lang/String;"

        /** `object Solo { fun hi(): String }` — the object's own class name, never `Solo$`. */
        const val OBJECT_CLASS_NAME: String = "kettle/sample/Solo"

        /** `Solo`'s singleton-instance field, kotlinc's own real backing (re-confirms `KettleClassFileWriter`'s KDoc). */
        const val OBJECT_INSTANCE_FIELD_MEMBER: String = "INSTANCE Lkettle/sample/Solo;"

        /** `Solo.hi()`'s measured descriptor — an INSTANCE method, not static (see [OBJECT_METHOD_IS_INSTANCE_NOT_STATIC]). */
        const val OBJECT_METHOD_MEMBER: String = "hi ()Ljava/lang/String;"

        /**
         * `object Solo`'s own declared methods (including `hi`) are INSTANCE methods on `Solo`, called
         * through the `INSTANCE` field — never `INVOKESTATIC`. 08-05's `Solo$` forwarder must therefore do
         * `GETSTATIC Solo.INSTANCE; ...; INVOKEVIRTUAL Solo.hi`, not `INVOKESTATIC Solo.hi`.
         */
        const val OBJECT_METHOD_IS_INSTANCE_NOT_STATIC: Boolean = true

        /**
         * **MEASUREMENT CONTRADICTS 08-02-PLAN.md's `<measured_expectations>`.** The plan expected NO
         * `Solo$.class` to exist at all. Compiling through [KettleCompilation] (the only compilation path
         * this test — and 08-05's real pipeline — has) necessarily runs the real `KettlePluginRegistrar`
         * too, and Kettle's OWN `IrGenerationExtension` already writes a bare, empty `Solo$.class` today
         * (`KettleClassFileWriter.emptyClass()`, predating this plan), independent of kotlinc. The measured
         * fact this plan actually needed is narrower and still true: **kotlinc itself** never authors
         * `Solo$` (`object Solo` compiles to `Solo.class` + `INSTANCE` alone) — every member kotlinc puts on
         * [OBJECT_MODULE_FACADE_CLASS_NAME] is exactly zero, proving the class present under that key is
         * Kettle's own bare placeholder, not something kotlinc compiled. This confirms the STATE.md-tracked
         * "carried-forward Phase 8 risk" (`Ext$package$`/module-facade `MODULE$` runtime gap): 08-05 must
         * AUGMENT this already-existing, already-named, empty class with real `MODULE$`/forwarder bytecode,
         * not create a brand-new class file.
         */
        const val OBJECT_MODULE_FACADE_CLASS_NAME: String = "kettle/sample/Solo$"
    }

    @Test
    fun `a plain kotlin file's top-level function lands on FileBaseKt as a public static`(
        @TempDir tmp: Path,
    ) {
        //language=kotlin
        val source =
            """
            package kettle.sample

            fun greet(name: String): String = "hi ${'$'}name"
            """.trimIndent()

        val members = compiledMembers(tmp, "Tops.kt" to source)

        assertTrue(members.containsKey(PLAIN_FACADE_CLASS_NAME), "measured: $members")
        assertTrue(
            members.getValue(PLAIN_FACADE_CLASS_NAME).staticMethods.contains(PLAIN_FACADE_GREET_MEMBER),
            "measured: $members",
        )
    }

    @Test
    fun `a file JvmName annotation renames the facade class`(
        @TempDir tmp: Path,
    ) {
        //language=kotlin
        val source =
            """
            @file:JvmName("Custom")

            package kettle.sample

            import kotlin.jvm.JvmName

            fun greet(name: String): String = "hi ${'$'}name"
            """.trimIndent()

        val members = compiledMembers(tmp, "Tops.kt" to source)

        assertTrue(members.containsKey(JVMNAME_FACADE_CLASS_NAME), "measured: $members")
        assertFalse(
            members.containsKey("kettle/sample/TopsKt"),
            "a naive <FileBase>Kt derivation would wrongly still see TopsKt; measured: $members",
        )
    }

    @Test
    fun `a JvmMultifileClass facade carries the public statics, and part classes carry the implementations`(
        @TempDir tmp: Path,
    ) {
        //language=kotlin
        val a =
            """
            @file:JvmMultifileClass
            @file:JvmName("EitherKt")

            package kettle.sample

            import kotlin.jvm.JvmMultifileClass
            import kotlin.jvm.JvmName

            fun alpha(): String = "a"
            """.trimIndent()

        //language=kotlin
        val b =
            """
            @file:JvmMultifileClass
            @file:JvmName("EitherKt")

            package kettle.sample

            import kotlin.jvm.JvmMultifileClass
            import kotlin.jvm.JvmName

            fun beta(): String = "b"
            """.trimIndent()

        val members = compiledMembers(tmp, "EitherA.kt" to a, "EitherB.kt" to b)

        assertTrue(members.containsKey(MULTIFILE_FACADE_CLASS_NAME), "measured: $members")
        val facadeStatics = members.getValue(MULTIFILE_FACADE_CLASS_NAME).staticMethods
        MULTIFILE_FACADE_STATIC_MEMBERS.forEach {
            assertTrue(facadeStatics.contains(it), "expected '$it' on the facade; measured: $members")
        }

        val partClassKeys = members.keys.filter { it.startsWith(MULTIFILE_PART_CLASS_NAME_PREFIX) }
        assertTrue(partClassKeys.isNotEmpty(), "expected at least one part class; measured: $members")
        assertEquals(MULTIFILE_PART_CLASS_NAMES.toSet(), partClassKeys.toSet(), "measured: $members")
    }

    @Test
    fun `an extension function compiles to a static whose first parameter is the receiver`(
        @TempDir tmp: Path,
    ) {
        //language=kotlin
        val source =
            """
            package kettle.sample

            fun String.shout(): String = this.uppercase()

            fun String.repeatTimes(n: Int): String = this.repeat(n)
            """.trimIndent()

        val members = compiledMembers(tmp, "Ext.kt" to source)

        assertTrue(members.containsKey(EXTENSION_FACADE_CLASS_NAME), "measured: $members")
        val statics = members.getValue(EXTENSION_FACADE_CLASS_NAME).staticMethods
        assertTrue(statics.contains(EXTENSION_NO_ARG_MEMBER), "measured: $members")
        assertTrue(statics.contains(EXTENSION_ONE_ARG_MEMBER), "measured: $members")
    }

    @Test
    fun `a kotlin object compiles to Name dot class with an INSTANCE field and no dollar module class`(
        @TempDir tmp: Path,
    ) {
        //language=kotlin
        val source =
            """
            package kettle.sample

            object Solo {
                fun hi(): String = "hi"
            }
            """.trimIndent()

        val members = compiledMembers(tmp, "Solo.kt" to source)

        assertTrue(members.containsKey(OBJECT_CLASS_NAME), "measured: $members")
        val solo = members.getValue(OBJECT_CLASS_NAME)
        assertTrue(solo.fields.contains(OBJECT_INSTANCE_FIELD_MEMBER), "measured: $members")
        assertTrue(solo.methods.contains(OBJECT_METHOD_MEMBER), "measured: $members")
        assertFalse(
            solo.staticMethods.contains(OBJECT_METHOD_MEMBER),
            "hi() must be an INSTANCE method, not static; measured: $members",
        )
        assertTrue(OBJECT_METHOD_IS_INSTANCE_NOT_STATIC)

        // kotlinc itself never authors Solo$: the class present at that key (written by Kettle's own
        // plugin, not kotlinc) carries exactly zero methods and zero fields today.
        assertTrue(members.containsKey(OBJECT_MODULE_FACADE_CLASS_NAME), "measured: $members")
        val soloModule = members.getValue(OBJECT_MODULE_FACADE_CLASS_NAME)
        assertTrue(soloModule.methods.isEmpty(), "measured: $members")
        assertTrue(soloModule.fields.isEmpty(), "measured: $members")
    }
}
