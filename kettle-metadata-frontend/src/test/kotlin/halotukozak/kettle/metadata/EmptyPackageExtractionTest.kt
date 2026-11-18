package halotukozak.kettle.metadata

import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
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
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmType
import kotlin.metadata.Modality
import kotlin.metadata.Visibility
import kotlin.metadata.jvm.JvmMetadataVersion
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.kind
import kotlin.metadata.modality
import kotlin.metadata.visibility

class EmptyPackageExtractionTest {
    private val plain = KTypeRef(packageName = null, simpleName = NES("Plain"), inEmptyPackage = true)
    private val base = KTypeRef(packageName = null, simpleName = NES("Base"), inEmptyPackage = true)

    private fun kmClass(className: String, parent: String?): KmClass = KmClass().apply {
        name = className
        kind = ClassKind.CLASS
        visibility = Visibility.PUBLIC
        modality = if (parent == null) Modality.OPEN else Modality.FINAL
        if (parent != null) {
            supertypes.add(KmType().apply { classifier = KmClassifier.Class(parent) })
        }
    }

    private fun classBytes(className: String, parent: String?): ByteArray {
        val metadata = KotlinClassMetadata.Class(kmClass(className, parent), JvmMetadataVersion(2, 0, 0), 0).write()
        val writer = ClassWriter(0)
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, className, null, parent ?: "java/lang/Object", null)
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

    private fun writeJar(directory: Path): Path {
        val jar = directory.resolve("empty-package.jar")
        ZipOutputStream(Files.newOutputStream(jar)).use { zip ->
            for ((className, parent) in listOf("Base" to null, "Plain" to "Base")) {
                zip.putNextEntry(ZipEntry("$className.class"))
                zip.write(classBytes(className, parent))
                zip.closeEntry()
            }
        }
        return jar
    }

    @Test
    fun `a metadata type naming a class without a package maps to an empty-package reference`() {
        val index = ClasspathIndex.of([kotlinStdlibJar])
        val mapper = MetadataTypeMapperImpl(index, MetadataDiagnostics())
        val type = KmType().apply { classifier = KmClassifier.Class("Plain") }

        val ref = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) { mapper.run { type.toKotlin() } }

        ref shouldEqual plain
    }

    @Test
    fun `a package-less class extracts without a package and with an empty-package parent`(
        @TempDir directory: Path
    ) {
        val index = ClasspathIndex.of([writeJar(directory)])
        val diagnostics = MetadataDiagnostics()
        val types = MetadataTypeMapperImpl(index, diagnostics)
        val extractor = MetadataClassExtractor(index, types, MetadataMemberExtractor(types, diagnostics), diagnostics)
        val root = index.resolve(JvmInternalName("Plain")) as ResolvedClassifier.KotlinAuthored

        val decl = extractor.extractClass(root.classFile, root.kmClass).shouldNotBeNull()
        decl.packageName.shouldBeNull()
        decl.superClass shouldEqual base
    }
}
