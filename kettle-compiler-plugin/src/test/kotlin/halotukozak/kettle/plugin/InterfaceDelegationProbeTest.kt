package halotukozak.kettle.plugin

import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.plugin.support.KettleCompilation
import halotukozak.kettle.plugin.support.KettleEmittedClasspath
import halotukozak.kettle.plugin.support.allClasses
import halotukozak.kettle.plugin.support.shouldCompile
import halotukozak.kettle.plugin.testing.shouldHaveNoEntryContaining
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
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
 * This file carries NO requirement ID.
 *
 * Probes what kotlinc emits for `class Store : Repo by b` — the `DELEGATED_MEMBER` forwarder methods'
 * names / descriptors / `ACC_SYNTHETIC` / `ACC_BRIDGE` flags, the `$$delegate_0` field — and whether
 * those forwarders survive `IrModuleExtractor` unchanged as ordinary eligible members. the
 * machine-readable `delegation zero-code:` and `generic-supertype delegation:` verdicts this
 * test measures decide the delegation scope and the generic-supertype refusal scope.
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
        val result = KettleCompilation.compile(
            "Repo.kt" to MONOMORPHIC_FIXTURE,
            "GRepo.kt" to GENERIC_FIXTURE,
            workingDir = tmp.toFile(),
            outputDir = out.toFile(),
        )
        result.shouldCompile()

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

    companion {
        //language=kotlin
        const val MONOMORPHIC_FIXTURE = """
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
        const val GENERIC_FIXTURE = """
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
        val STORE_FORWARDER_MEMBERS: List<String> = [
            "<init>(Lkettle/sample/Backing;)V",
            "find(I)Ljava/lang/String;",
            "getCount()I",
            "getCursor()I",
            "setCursor(I)V",
        ]

        /** `kettle/sample/Store`'s delegate field name. Fixture: `class Store : Repo by b`. */
        const val DELEGATE_FIELD_NAME: String = $$$"$$delegate_0"

        /** Whether every `Store` forwarder (find/getCount/getCursor/setCursor) carries `ACC_SYNTHETIC`. */
        const val FORWARDERS_ARE_ACC_SYNTHETIC: Boolean = false

        /** Whether every `Store` forwarder carries `ACC_BRIDGE`. */
        const val FORWARDERS_ARE_ACC_BRIDGE: Boolean = false

        /** Every `pick`-named method of `kettle/sample/GStore`, `name+descriptor`, sorted. Fixture 2. */
        val GSTORE_PICK_DESCRIPTORS: List<String> = [
            "pick()Ljava/lang/Integer;", // the resolved forwarder — GRepo<Int> arg is carried through
            "pick()Ljava/lang/Object;", // the erased bridge kotlinc pairs with it
        ]

        /** The extracted `GStore.pick` return type, rendered `packageName.simpleName`. Fixture 2. */
        const val GSTORE_PICK_EXTRACTED_RETURN_TYPE: String = "kotlin.Int"
    }

    @Test
    fun `kotlinc emits real forwarder methods and a delegate field on the delegating class`(
        @TempDir tmp: Path,
    ) {
        val [classes] = compileFixtures(tmp)
        val store = classes.getValue("kettle/sample/Store")

        store.methods.map { it.nameDescriptor }.sorted() shouldEqual STORE_FORWARDER_MEMBERS

        val delegateField = store.fields.single { "delegate" in it.name }
        withClue("delegate field name drifted; measured fields: " + store.fields.map { it.name }) {
            delegateField.name shouldEqual DELEGATE_FIELD_NAME
        }

        val forwarders = store.methods.filter { it.name in ["find", "getCount", "getCursor", "setCursor"] }
        withClue("expected 4 forwarders; measured: " + store.methods.map { it.name }) { forwarders shouldHaveSize 4 }

        val anySynthetic = forwarders.any { it.access and Opcodes.ACC_SYNTHETIC != 0 }
        val allSynthetic = forwarders.all { it.access and Opcodes.ACC_SYNTHETIC != 0 }
        val anyBridge = forwarders.any { it.access and Opcodes.ACC_BRIDGE != 0 }
        val allBridge = forwarders.all { it.access and Opcodes.ACC_BRIDGE != 0 }
        withClue("forwarders disagree on ACC_SYNTHETIC — the single boolean is ambiguous") {
            allSynthetic shouldEqual anySynthetic
        }
        withClue("forwarders disagree on ACC_BRIDGE — the single boolean is ambiguous") {
            allBridge shouldEqual anyBridge
        }
        withClue(
            "forwarder ACC_SYNTHETIC finding drifted; per-forwarder access: " +
                forwarders.joinToString { "${it.name}=0x${Integer.toHexString(it.access)}" },
        ) {
            allSynthetic shouldEqual FORWARDERS_ARE_ACC_SYNTHETIC
        }
        withClue(
            "forwarder ACC_BRIDGE finding drifted; per-forwarder access: " +
                forwarders.joinToString { "${it.name}=0x${Integer.toHexString(it.access)}" },
        ) {
            allBridge shouldEqual FORWARDERS_ARE_ACC_BRIDGE
        }
    }

    @Test
    fun `the delegated members survive IrModuleExtractor as ordinary eligible members`(
        @TempDir tmp: Path,
    ) {
        val [_, modules] = compileFixtures(tmp)
        val store = allClasses(modules).first { it.fullName == NES("kettle.sample.Store") }

        store.functions.shouldExist { it.name == NES("find") }
        val count = store.properties.firstOrNull { it.name.toString() == "count" }
        count.shouldNotBeNull()
        val cursor = store.properties.firstOrNull { it.name.toString() == "cursor" }.shouldNotBeNull()
        cursor.isMutable.shouldBeTrue()

        store.superInterfaces.shouldExist { it.dottedName == NES("kettle.sample.Repo") }

        val extractedNames = store.functions.map { it.name.toString() } + store.properties.map { it.name.toString() }
        extractedNames shouldHaveNoEntryContaining "delegate"
    }

    @Test
    fun `the delegate field never reaches the emitted TASTY`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Repo.kt" to MONOMORPHIC_FIXTURE)

        val tastyFiles = Files.walk(out.classesDir).use { paths ->
            paths.filter { it.name.endsWith(".tasty") }.toList()
        }
        withClue("no .tasty emitted under ${out.classesDir}") { tastyFiles.shouldNotBeEmpty() }
        for (tasty in tastyFiles) {
            val bytes = Files.readAllBytes(tasty)
            withClue("emitted ${out.classesDir.relativize(tasty)} contains the ASCII bytes `delegate_0`") {
                containsSubsequence(bytes, DELEGATE_MARKER_BYTES).shouldBeFalse()
            }
        }

        out.kettleWarnings.shouldBeEmpty()
        out.attribution.runtimeBacking.skipped
            .shouldBeEmpty()
    }

    @Test
    fun `a generic supertype's forwarder carries a resolved or an erased type`(
        @TempDir tmp: Path,
    ) {
        val [classes, modules] = compileFixtures(tmp)

        val gstore = classes.getValue("kettle/sample/GStore")
        gstore.methods
            .filter { it.name == "pick" }
            .map { it.nameDescriptor }
            .sorted() shouldEqual
            GSTORE_PICK_DESCRIPTORS

        val extractedGStore = allClasses(modules).first { it.fullName == NES("kettle.sample.GStore") }
        val pick = extractedGStore.functions.first { it.name == NES("pick") }
        val rendered = "${pick.returnType.packageName}.${pick.returnType.simpleName}"
        withClue(
            "isTypeParameterRef=${pick.returnType.isTypeParameterRef}",
        ) {
            rendered shouldEqual GSTORE_PICK_EXTRACTED_RETURN_TYPE
        }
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
