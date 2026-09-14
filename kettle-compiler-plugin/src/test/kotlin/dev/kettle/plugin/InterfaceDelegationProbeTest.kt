package dev.kettle.plugin

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.plugin.support.KettleCompilation
import dev.kettle.plugin.support.KettleEmittedClasspath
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
 * This file carries NO requirement ID. DELEG-01 is ticked only by 12-03.
 *
 * Probes what kotlinc emits for `class Store : Repo by b` — the `DELEGATED_MEMBER` forwarder methods'
 * names / descriptors / `ACC_SYNTHETIC` / `ACC_BRIDGE` flags, the `$$delegate_0` field — and whether
 * those forwarders survive `IrModuleExtractor` unchanged as ordinary eligible members. 12-DELEGATION-PROBE.md
 * writes the machine-readable `delegation zero-code:` and `generic-supertype delegation:` verdicts this
 * test measures; 12-02's scope branches on the first, 12-03's refusal scope on the second.
 *
 * The `ClassInfo` / `compiledClasses` ASM read-back shape is copied from `FacadeJvmGroundTruthTest`
 * (`ClassReader`, `SKIP_CODE or SKIP_DEBUG or SKIP_FRAMES`), extended to also record each member's raw
 * `access` int, which `FacadeJvmGroundTruthTest` does not.
 */
class InterfaceDelegationProbeTest {
    private data class MemberInfo(
        val name: String,
        val descriptor: String,
        val access: Int,
    ) {
        val nameDescriptor: String get() = "$name$descriptor"
    }

    private data class ClassInfo(val methods: List<MemberInfo>, val fields: List<MemberInfo>)

    /** Compiles both fixtures through the real Kettle-attached kotlinc; returns ASM read-back + extracted model. */
    private fun compileFixtures(tmp: Path): Pair<Map<String, ClassInfo>, List<KModule>> {
        val out = Files.createDirectories(tmp.resolve("classes"))
        val result =
            KettleCompilation.compile(
                "Repo.kt" to MONOMORPHIC_FIXTURE,
                "GRepo.kt" to GENERIC_FIXTURE,
                workingDir = tmp.toFile(),
                outputDir = out.toFile(),
            )
        assertTrue(result.success, "reference compile failed:\n" + result.messages)

        val classes =
            Files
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
        const val MONOMORPHIC_FIXTURE =
            """
            package kettle.sample

            interface Repo {
                fun find(id: Int): String
                val count: Int
                var cursor: Int
            }

            class Backing : Repo {
                override fun find(id: Int): String = "row" + id
                override val count: Int = 3
                override var cursor: Int = 0
            }

            class Store(b: Backing) : Repo by b
            """

        //language=kotlin
        const val GENERIC_FIXTURE =
            """
            package kettle.sample

            interface GRepo<T> {
                fun pick(): T
            }

            class GBacking : GRepo<Int> {
                override fun pick(): Int = 42
            }

            class GStore(b: GBacking) : GRepo<Int> by b
            """

        /** ASCII byte sequence the delegate field name contains — a raw-byte scan target for the TASTY name table. */
        val DELEGATE_MARKER_BYTES: ByteArray = "delegate_0".toByteArray(Charsets.US_ASCII)

        // ---- measured, filled in from the first (deliberately-failing) run ----

        /** `kettle/sample/Store`'s declared methods, `name+descriptor`, sorted. Fixture: `class Store : Repo by b`. */
        val STORE_FORWARDER_MEMBERS: List<String> =
            listOf(
                "<init>(Lkettle/sample/Backing;)V",
                "find(I)Ljava/lang/String;",
                "getCount()I",
                "getCursor()I",
                "setCursor(I)V",
            )

        /** `kettle/sample/Store`'s delegate field name. Fixture: `class Store : Repo by b`. */
        const val DELEGATE_FIELD_NAME: String = "\$\$delegate_0"

        /** Whether every `Store` forwarder (find/getCount/getCursor/setCursor) carries `ACC_SYNTHETIC`. */
        const val FORWARDERS_ARE_ACC_SYNTHETIC: Boolean = false

        /** Whether every `Store` forwarder carries `ACC_BRIDGE`. */
        const val FORWARDERS_ARE_ACC_BRIDGE: Boolean = false

        /** Every `pick`-named method of `kettle/sample/GStore`, `name+descriptor`, sorted. Fixture 2. */
        val GSTORE_PICK_DESCRIPTORS: List<String> =
            listOf(
                "pick()Ljava/lang/Integer;", // the resolved forwarder — GRepo<Int> arg is carried through
                "pick()Ljava/lang/Object;", // the erased bridge kotlinc pairs with it
            )

        /** The extracted `GStore.pick` return type, rendered `packageName.simpleName`. Fixture 2. */
        const val GSTORE_PICK_EXTRACTED_RETURN_TYPE: String = "kotlin.Int"
    }

    @Test
    fun `kotlinc emits real forwarder methods and a delegate field on the delegating class`(
        @TempDir tmp: Path,
    ) {
        val (classes, _) = compileFixtures(tmp)
        val store = classes.getValue("kettle/sample/Store")

        assertEquals(
            STORE_FORWARDER_MEMBERS,
            store.methods.map { it.nameDescriptor }.sorted(),
            "Store's declared method set drifted; measured: " + store.methods.map { it.nameDescriptor }.sorted(),
        )

        val delegateField = store.fields.single { it.name.contains("delegate") }
        assertEquals(
            DELEGATE_FIELD_NAME,
            delegateField.name,
            "delegate field name drifted; measured fields: " + store.fields.map { it.name },
        )

        val forwarders = store.methods.filter { it.name in setOf("find", "getCount", "getCursor", "setCursor") }
        assertEquals(4, forwarders.size, "expected 4 forwarders; measured: " + store.methods.map { it.name })

        val anySynthetic = forwarders.any { it.access and Opcodes.ACC_SYNTHETIC != 0 }
        val allSynthetic = forwarders.all { it.access and Opcodes.ACC_SYNTHETIC != 0 }
        val anyBridge = forwarders.any { it.access and Opcodes.ACC_BRIDGE != 0 }
        val allBridge = forwarders.all { it.access and Opcodes.ACC_BRIDGE != 0 }
        assertEquals(
            anySynthetic,
            allSynthetic,
            "forwarders disagree on ACC_SYNTHETIC — the single boolean is ambiguous",
        )
        assertEquals(anyBridge, allBridge, "forwarders disagree on ACC_BRIDGE — the single boolean is ambiguous")
        assertEquals(
            FORWARDERS_ARE_ACC_SYNTHETIC,
            allSynthetic,
            "forwarder ACC_SYNTHETIC finding drifted; per-forwarder access: " +
                forwarders.joinToString { "${it.name}=0x${Integer.toHexString(it.access)}" },
        )
        assertEquals(
            FORWARDERS_ARE_ACC_BRIDGE,
            allBridge,
            "forwarder ACC_BRIDGE finding drifted; per-forwarder access: " +
                forwarders.joinToString { "${it.name}=0x${Integer.toHexString(it.access)}" },
        )
    }

    @Test
    fun `the delegated members survive IrModuleExtractor as ordinary eligible members`(
        @TempDir tmp: Path,
    ) {
        val (_, modules) = compileFixtures(tmp)
        val store = allClasses(modules).first { it.fullName == "kettle.sample.Store" }

        assertTrue(
            store.functions.any { it.name == "find" },
            "extracted Store.functions: " + store.functions.map { it.name },
        )
        val count = store.properties.firstOrNull { it.name == "count" }
        val cursor = store.properties.firstOrNull { it.name == "cursor" }
        assertTrue(count != null, "extracted Store.properties: " + store.properties.map { it.name })
        assertTrue(cursor != null, "extracted Store.properties: " + store.properties.map { it.name })
        assertTrue(cursor!!.isMutable, "delegated `var cursor` must extract as mutable")

        assertTrue(
            store.superInterfaces.any { it.dottedName == "kettle.sample.Repo" },
            "extracted Store.superInterfaces: " + store.superInterfaces.map { it.dottedName },
        )

        val extractedNames = store.functions.map { it.name } + store.properties.map { it.name }
        assertFalse(
            extractedNames.any { it.contains("delegate") },
            "the \$\$delegate_0 IrField must be dropped by the extractor; extracted members: $extractedNames",
        )
    }

    @Test
    fun `the delegate field never reaches the emitted TASTY`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Repo.kt" to MONOMORPHIC_FIXTURE)

        val tastyFiles =
            Files.walk(out.classesDir).use { paths ->
                paths.filter { it.name.endsWith(".tasty") }.toList()
            }
        assertTrue(tastyFiles.isNotEmpty(), "no .tasty emitted under ${out.classesDir}")
        for (tasty in tastyFiles) {
            val bytes = Files.readAllBytes(tasty)
            assertFalse(
                containsSubsequence(bytes, DELEGATE_MARKER_BYTES),
                "emitted ${out.classesDir.relativize(tasty)} contains the ASCII bytes `delegate_0`",
            )
        }

        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no skipped runtime-backing forwarders; got: ${out.attribution.runtimeBacking.skipped}",
        )
    }

    @Test
    fun `a generic supertype's forwarder carries a resolved or an erased type`(
        @TempDir tmp: Path,
    ) {
        val (classes, modules) = compileFixtures(tmp)

        val gstore = classes.getValue("kettle/sample/GStore")
        assertEquals(
            GSTORE_PICK_DESCRIPTORS,
            gstore.methods.filter { it.name == "pick" }.map { it.nameDescriptor }.sorted(),
            "GStore's pick method set drifted; measured: " +
                gstore.methods.filter { it.name == "pick" }.map { it.nameDescriptor },
        )

        val extractedGStore = allClasses(modules).first { it.fullName == "kettle.sample.GStore" }
        val pick = extractedGStore.functions.first { it.name == "pick" }
        val rendered = "${pick.returnType.packageName}.${pick.returnType.simpleName}"
        assertEquals(
            GSTORE_PICK_EXTRACTED_RETURN_TYPE,
            rendered,
            "extracted GStore.pick return type drifted; measured: $rendered (isTypeParameterRef=${pick.returnType.isTypeParameterRef})",
        )
    }

    private fun containsSubsequence(haystack: ByteArray, needle: ByteArray): Boolean {
        if (needle.isEmpty() || haystack.size < needle.size) return false
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) if (haystack[i + j] != needle[j]) continue@outer
            return true
        }
        return false
    }
}
