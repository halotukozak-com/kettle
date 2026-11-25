package halotukozak.kettle.metadata

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.onSmallStack
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.metadata.ClassKind
import kotlin.metadata.KmClass
import kotlin.metadata.Modality
import kotlin.metadata.Visibility
import kotlin.metadata.jvm.JvmMetadataVersion
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.kind
import kotlin.metadata.modality
import kotlin.metadata.visibility

class DeepNestedClassExtractionTest {
    private val stackBytes = 262144L
    private val depth = 2000

    private val topLevel = "deep/Level"

    private fun internalNameAt(level: Int): String = topLevel + "\$N".repeat(level)

    private fun kmClassAt(level: Int): KmClass = KmClass().apply {
        name = topLevel + ".N".repeat(level)
        kind = ClassKind.CLASS
        visibility = Visibility.PUBLIC
        modality = Modality.FINAL
        if (level < depth) nestedClasses.add("N")
    }

    private fun classBytesAt(level: Int): ByteArray {
        val metadata = KotlinClassMetadata.Class(kmClassAt(level), JvmMetadataVersion(2, 0, 0), 0).write()
        val writer = ClassWriter(0)
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, internalNameAt(level), null, "java/lang/Object", null)
        val annotation = writer.visitAnnotation("Lkotlin/Metadata;", true)
        annotation.visit("k", metadata.kind)
        annotation.visit("mv", metadata.metadataVersion)
        annotation.visit("xi", metadata.extraInt)
        val data1 = annotation.visitArray("d1")
        metadata.data1.forEach { data1.visit(null, it) }
        data1.visitEnd()
        val data2 = annotation.visitArray("d2")
        metadata.data2.forEach { data2.visit(null, it) }
        data2.visitEnd()
        annotation.visitEnd()
        writer.visitEnd()
        return writer.toByteArray()
    }

    private fun writeChainJar(directory: Path): Path {
        val jar = directory.resolve("deep-chain.jar")
        ZipOutputStream(Files.newOutputStream(jar)).use { zip ->
            for (level in 0..depth) {
                zip.putNextEntry(ZipEntry(internalNameAt(level) + ".class"))
                zip.write(classBytesAt(level))
                zip.closeEntry()
            }
        }
        return jar
    }

    private fun chainDepthOf(root: KClassDecl): Int {
        var current = root
        var levels = 0
        while (current.nested.isNotEmpty()) {
            current = current.nested.single()
            levels++
        }
        return levels
    }

    @Test
    fun `a nested-class chain 2000 deep extracts on a 256 KiB stack`(
        @TempDir directory: Path
    ) {
        val index = ClasspathIndex.of([writeChainJar(directory)])
        val diagnostics = MetadataDiagnostics()
        val types = MetadataTypeMapperImpl(index, diagnostics)
        val extractor = MetadataClassExtractor(index, types, MetadataMemberExtractor(types, diagnostics), diagnostics)
        val root = index.resolve(JvmInternalName(topLevel)) as ResolvedClassifier.KotlinAuthored
        onSmallStack(stackBytes) {
            val decl = extractor.extractClass(root.classFile, root.kmClass).shouldNotBeNull()
            chainDepthOf(decl) shouldEqual depth
        }
    }
}
