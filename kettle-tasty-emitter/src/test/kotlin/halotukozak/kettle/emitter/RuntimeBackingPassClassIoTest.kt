package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.classfile.ClassFileStore
import halotukozak.kettle.emitter.classfile.DefaultReceiverSource
import halotukozak.kettle.emitter.classfile.RuntimeBackingPass
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.classfile.render
import halotukozak.kettle.emitter.classfile.sidecarKindTag
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrowAny
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.paths.shouldNotExist
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/**
 * Pins what [RuntimeBackingPass] leaves behind (every byte under the directory, the report, the remaining
 * files) and how often it touches the disk, using the stub class files of [RuntimeBackingPassTest].
 */
class RuntimeBackingPassClassIoTest {
    private val fixtures = RuntimeBackingPassTest()

    private fun write(
        tmp: Path,
        internalName: String,
        bytes: ByteArray
    ) {
        val path = tmp.resolve("$internalName.class")
        Files.createDirectories(path.parent)
        Files.write(path, bytes)
    }

    private fun writeSidecar(
        tmp: Path,
        spec: RuntimeBackingSpec,
        nameSuffix: String = ""
    ) {
        val tag = RuntimeBackingSpec.sidecarKindTag(spec)
        val path = tmp.resolve("${spec.rootInternalName}.$tag$nameSuffix.${RuntimeBackingSpec.SIDECAR_EXTENSION}")
        Files.createDirectories(path.parent)
        Files.writeString(path, RuntimeBackingSpec.render(spec))
    }

    private val leafInternalName = "kettle/sample/Leaf"

    private val leafClassBytes: ByteArray
        get() = fixtures.buildClass(
            leafInternalName,
            "java/lang/Object",
            fields = [RuntimeBackingPassTest.FieldSpec(AccessFlag.PRIVATE or AccessFlag.FINAL, "size", "I")],
            methods = [
                fixtures.intFieldCtorCalling(leafInternalName, "java/lang/Object"),
                fixtures.getSizeReturningField(leafInternalName),
                RuntimeBackingPassTest.MethodSpec(AccessFlag.PUBLIC, "get", "(I)I") {
                    visitVarInsn(Opcode.ILOAD, 1)
                    visitInsn(Opcode.IRETURN)
                },
                RuntimeBackingPassTest.MethodSpec(
                    AccessFlag.PUBLIC or AccessFlag.STATIC,
                    $$"hello$default",
                    "(Lkettle/sample/Leaf;IJILjava/lang/Object;)Ljava/lang/String;",
                ) {
                    visitLdcInsn("hi")
                    visitInsn(Opcode.ARETURN)
                },
            ],
        )

    /** Three specs on one root class: plain accessors, a default forward and an operator alias. */
    private fun writeLeafWithThreeSpecs(tmp: Path) {
        write(tmp, leafInternalName, leafClassBytes)
        val root = JvmInternalName(leafInternalName)
        writeSidecar(
            tmp,
            RuntimeBackingSpec.PlainAccessors(
                rootInternalName = root,
                moduleInternalName = null,
                simpleName = NES("Leaf"),
                accessors = [RuntimeBackingSpec.Accessor(NES("size"), Descriptor("I"))],
            ),
        )
        writeSidecar(
            tmp,
            RuntimeBackingSpec.DefaultForward(
                rootInternalName = root,
                moduleInternalName = null,
                simpleName = NES("Leaf"),
                defaultForwarders = [
                    RuntimeBackingSpec.DefaultForwarder(
                        name = NES("hello"),
                        descriptor = Descriptor("()Ljava/lang/String;"),
                        hostInternalName = root,
                        defaultMethodDescriptor = Descriptor(
                            "(Lkettle/sample/Leaf;IJILjava/lang/Object;)Ljava/lang/String;",
                        ),
                        receiverSource = DefaultReceiverSource.ALOAD_THIS,
                        mask = 3,
                        droppedParamDescriptors = [Descriptor("I"), Descriptor("J")],
                    ),
                ],
            ),
        )
        writeSidecar(
            tmp,
            RuntimeBackingSpec.OperatorAliasRoot(
                rootInternalName = root,
                moduleInternalName = null,
                simpleName = NES("Leaf"),
                operatorAliases = [
                    RuntimeBackingSpec.OperatorAlias(
                        name = NES("apply"),
                        descriptor = Descriptor("(I)I"),
                        hostInternalName = root,
                        realMethodName = NES("get"),
                        receiverSource = DefaultReceiverSource.ALOAD_THIS,
                    ),
                ],
            ),
        )
    }

    /** Every kind of cross-spec dependency the pass has, in one directory. */
    private fun writeMixedDirectory(tmp: Path) {
        // case class: root plus companion module
        Scala3TastyEmitter().writeTo(fixtures.caseUnit, tmp, createRootClassFile = false)
        write(tmp, "kettle/sample/Point", fixtures.stubPointBytes())
        // enum: root plus module
        writeSidecar(tmp, fixtures.colorSpec)
        write(tmp, "kettle/sample/Color", fixtures.stubColorBytes())
        // module facade over a host class
        writeSidecar(tmp, fixtures.facadeSpec)
        write(tmp, "kettle/sample/TopsKt", fixtures.stubTopsKtBytes())
        // module facade implementing a sealed interface: the interface file is patched
        writeSidecar(
            tmp,
            RuntimeBackingSpec.ModuleFacade(
                rootInternalName = JvmInternalName("kettle/sample/Dot"),
                moduleInternalName = JvmInternalName($$"kettle/sample/Dot$"),
                simpleName = NES("Dot"),
                interfaceInternalNames = [JvmInternalName("kettle/sample/Shape")],
                facade = RuntimeBackingSpec.FacadeForwarders(forwarders = [], defaultForwarders = []),
            ),
        )
        write(
            tmp,
            "kettle/sample/Shape",
            fixtures.sealedInterfaceBytes("kettle/sample/Shape", ["kettle/sample/Dot", "kettle/sample/Line"]),
        )
        // value class: the module facade written first is augmented by the value-class spec
        val idRoot = JvmInternalName("kettle/sample/Id")
        val idModule = JvmInternalName($$"kettle/sample/Id$")
        writeSidecar(
            tmp,
            RuntimeBackingSpec.ModuleFacade(
                rootInternalName = idRoot,
                moduleInternalName = idModule,
                simpleName = NES("Id"),
                facade = RuntimeBackingSpec.FacadeForwarders(forwarders = [], defaultForwarders = []),
            ),
        )
        writeSidecar(
            tmp,
            RuntimeBackingSpec.ValueClass(
                rootInternalName = idRoot,
                moduleInternalName = idModule,
                simpleName = NES("Id"),
                accessors = [RuntimeBackingSpec.Accessor(NES("value"), Descriptor("I"))],
            ),
        )
        write(tmp, "kettle/sample/Id", fixtures.buildClass("kettle/sample/Id", "java/lang/Object"))
        // three specs on one root
        writeLeafWithThreeSpecs(tmp)
        // interface static forwarders are deferred and run after every other spec
        write(tmp, "kettle/sample/Greeter", fixtures.greeterInterfaceBytes())
        writeSidecar(tmp, fixtures.interfaceStaticForwardersSpec())
        // a spec whose root class is missing
        writeSidecar(
            tmp,
            RuntimeBackingSpec.PlainAccessors(
                rootInternalName = JvmInternalName("kettle/sample/Missing"),
                moduleInternalName = null,
                simpleName = NES("Missing"),
                accessors = [RuntimeBackingSpec.Accessor(NES("x"), Descriptor("I"))],
            ),
        )
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** Every file under [dir] with its digest, then the report, as one comparable text. */
    private fun describe(dir: Path, report: RuntimeBackingPass.Report): String {
        val files = Files.walk(dir).use { stream ->
            stream
                .filter { Files.isRegularFile(it) }
                .map { dir.relativize(it).toString() to sha256(Files.readAllBytes(it)) }
                .sorted(compareBy { it.first })
                .toList()
        }
        return buildString {
            files.forEach { (path, digest) -> appendLine("$path $digest") }
            report.backed.forEach { appendLine("backed ${dir.relativize(it)}") }
            report.skipped.forEach { appendLine("skipped $it") }
            report.verified.forEach { appendLine("verified $it") }
        }
    }

    /** Captured on the pass before any class file caching; the digests must never change. */
    private val expectedMixedDirectory = $$"""
            kettle/sample/Color$.class 78f5bdf3b6ae0dc90f27205fc8bff6f8684fe1baecab8e6d1d72751cc66edc17
            kettle/sample/Color.class f084a07501bfe2a0a53ec1ac149a7af33999101ace79488d5f05a68a6b4b498d
            kettle/sample/Dot$.class d3f738e4a7b90e9f8d95281a46496264b2d493c51a5fcef81d7b070802eef284
            kettle/sample/Greeter.class 4dc74430553e977c97d49853159d0c53599883521298ba9082752590bc45e76e
            kettle/sample/Id$.class 8bb21c3fdd2f0737591b1f2fa94471fabfec061e7f28f589a728f52283cf68e9
            kettle/sample/Id.class c24dad0eb03154cc935df4f07ac8fccaec14e572a3cd41a394ed9990cce780eb
            kettle/sample/Leaf.class 4fef8aaade94fe3a7513370b02e73c16d700366536289f9a71884553474e7a35
            kettle/sample/Point$.class 1380a995fdec513793c5df96faa0e5b2f384252ce4fc95f3ef1a5e5b15320e36
            kettle/sample/Point.class f47f3b0d72490a076d0cd6a6ba78d3925a4a06100bd773cb8cdd22ea5c9ff667
            kettle/sample/Point.tasty e8db88accd53587115dce4e959d89db467f700c73880c68daea70c4201043857
            kettle/sample/Shape.class 4b8cd746bb39cc4012cf12c0d83c4d55bf573165a101b36e4847d7df3161e4bf
            kettle/sample/Tops$package$.class 1b86a6da997142adf51ba38cd1352df215eec6454695506c814d08e82cbce7de
            kettle/sample/TopsKt.class 946fd527066a7d487893e4b1d0be40a62d4a631bd106a81b048c904858c97cda
            backed kettle/sample/Color.class
            backed kettle/sample/Color$.class
            backed kettle/sample/Dot$.class
            backed kettle/sample/Shape.class
            backed kettle/sample/Id$.class
            backed kettle/sample/Id$.class
            backed kettle/sample/Leaf.class
            backed kettle/sample/Leaf.class
            backed kettle/sample/Leaf.class
            backed kettle/sample/Point.class
            backed kettle/sample/Point$.class
            backed kettle/sample/Tops$package$.class
            backed kettle/sample/Greeter.class
            skipped kettle: kettle/sample/Missing.class not found; runtime backing skipped

    """.trimIndent()

    @Test
    fun `the mixed directory ends up with the same bytes and the same report`(
        @TempDir tmp: Path,
    ) {
        writeMixedDirectory(tmp)

        val report = RuntimeBackingPass.run(tmp)

        describe(tmp, report) shouldEqual expectedMixedDirectory
    }

    @Test
    fun `reads and writes each class file at most once for three specs on one root`(
        @TempDir tmp: Path,
    ) {
        writeLeafWithThreeSpecs(tmp)
        val store = ClassFileStore()

        val report = RuntimeBackingPass.run(tmp, { null }, store)

        store.diskReads shouldBeLessThanOrEqual 1
        store.diskWrites shouldBeLessThanOrEqual 1
    }

    @Test
    fun `a spec that throws leaves the classes rewritten before it on disk and its own sidecar deleted`(
        @TempDir tmp: Path,
    ) {
        Scala3TastyEmitter().writeTo(fixtures.caseUnit, tmp, createRootClassFile = false)
        val pointFile = tmp.resolve("kettle/sample/Point.class")
        val pointStub = fixtures.stubPointBytes()
        Files.write(pointFile, pointStub)
        val corruptSpec = RuntimeBackingSpec.PlainAccessors(
            rootInternalName = JvmInternalName("kettle/sample/Zebra"),
            moduleInternalName = null,
            simpleName = NES("Zebra"),
            accessors = [RuntimeBackingSpec.Accessor(NES("x"), Descriptor("I"))],
        )
        write(tmp, "kettle/sample/Zebra", byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8))
        writeSidecar(tmp, corruptSpec)
        val laterSpec = corruptSpec.copy(
            rootInternalName = JvmInternalName("kettle/sample/Zulu"),
            simpleName = NES("Zulu"),
        )
        write(tmp, "kettle/sample/Zulu", fixtures.buildClass("kettle/sample/Zulu", "java/lang/Object"))
        writeSidecar(tmp, laterSpec)

        shouldThrowAny { RuntimeBackingPass.run(tmp) }

        val rewritten = Files.readAllBytes(pointFile)
        (rewritten.contentEquals(pointStub)) shouldEqual false
        tmp.resolve($$"kettle/sample/Point$.class").shouldExist()
        tmp.resolve("kettle/sample/Point.kettle-backing").shouldNotExist()
        tmp.resolve("kettle/sample/Zebra.plain_accessors.kettle-backing").shouldNotExist()
        tmp.resolve("kettle/sample/Zulu.plain_accessors.kettle-backing").shouldExist()
        Files
            .walk(tmp)
            .use { s -> s.filter { it.toString().endsWith(".kettle-backing") }.toList() } shouldHaveSize 1
    }

    @Test
    fun `external class bytes are consulted only for classes outside the directory`(
        @TempDir tmp: Path,
    ) {
        writeMixedDirectory(tmp)
        val asked = mutableListOf<JvmInternalName>()

        val report = RuntimeBackingPass.run(tmp) { name ->
            asked += name
            null
        }

        asked shouldEqual emptyList()
        (report.backed.isNotEmpty()) shouldEqual true
    }
}
