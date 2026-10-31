package dev.kettle.testkit

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import java.nio.file.Path
import java.util.zip.ZipFile
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmType
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.jvm.Metadata

private const val METADATA_DESC = "Lkotlin/Metadata;"

// The same @Metadata-off-a-classfile reading recipe ContextReceiverTypesMeasurementTest.kt /
// MultiFileFacadeFixtureTest.kt use -- copied (not shared), per this project's own established
// convention for this exact recipe.
private fun classNodeOf(bytes: ByteArray): ClassNode = ClassNode().also {
    ClassReader(bytes).accept(it, ClassReader.SKIP_CODE)
}

private fun ClassNode.metadataAnnotation(): AnnotationNode? = visibleAnnotations.orEmpty().firstOrNull {
    it.desc == METADATA_DESC
}

@Suppress("UNCHECKED_CAST")
private fun <T> AnnotationNode.value(key: String): T? {
    val vs = values ?: return null
    for (i in 0 until vs.size / 2) if (vs[i * 2] == key) return vs[i * 2 + 1] as T?
    return null
}

private fun ClassNode.reconstructMetadataAnnotation(): Metadata? {
    val ann = metadataAnnotation() ?: return null
    return Metadata(
        kind = ann.value<Int>("k"),
        metadataVersion = ann.value<List<Int>>("mv")?.toIntArray(),
        data1 = ann.value<List<String>>("d1")?.toTypedArray(),
        data2 = ann.value<List<String>>("d2")?.toTypedArray(),
        extraString = ann.value<String>("xs"),
        packageName = ann.value<String>("pn"),
        extraInt = ann.value<Int>("xi"),
    )
}

/** Every classfile entry name in [jar]. */
private fun entryNames(jar: Path): List<String> = ZipFile(jar.toFile()).use { zip ->
    zip
        .entries()
        .asSequence()
        .map { it.name }
        .toList()
}

private fun classBytes(jar: Path, entry: String): ByteArray = ZipFile(jar.toFile()).use { zip ->
    val e = zip.getEntry(entry) ?: error("no entry '$entry' in $jar")
    zip.getInputStream(e).use { it.readBytes() }
}

/** Reads one `.class` entry's `@Metadata` as a [KotlinClassMetadata], failing loudly if there is none. */
private fun readMetadata(jar: Path, entry: String): KotlinClassMetadata {
    val node = classNodeOf(classBytes(jar, entry))
    val ann = node.reconstructMetadataAnnotation() ?: error("$entry in $jar carries no @kotlin.Metadata")
    return KotlinClassMetadata.readLenient(ann)
}

/** `classifier` rendered as a short, grep-friendly string for println evidence. */
private fun KmClassifier.render(): String = when (this) {
    is KmClassifier.Class -> "Class($name)"
    is KmClassifier.TypeAlias -> "TypeAlias($name)"
    is KmClassifier.TypeParameter -> "TypeParameter($id)"
}

/** `type` rendered as `classifier` plus, if present, `abbreviatedType.classifier`. */
private fun KmType.render(): String =
    "classifier=${classifier.render()}" + (abbreviatedType?.let { " abbreviatedType=${it.classifier.render()}" } ?: "")

/**
 * **MEASUREMENT.** Pins the real compiled `@Metadata` shape of `actualTypeAliasFixtureJar`
 * (`kettle.aliasfix.*`) -- a genuine `-Xmulti-platform -Xcommon-sources` kotlinc compile of an
 * `expect class AtomicRef<V>` plus a JVM `actual typealias AtomicRef<V> = AtomicReference<V>`. This is
 * the measured premise the alias-name-preserving pickler change builds against.
 */
class ActualTypeAliasFixtureHygieneTest {
    private val jar: Path = Path.of(
        System.getProperty("kettle.actualTypeAliasFixture.jar")
            ?: error("kettle.actualTypeAliasFixture.jar is not set -- run via Gradle: ./gradlew :kettle-testkit:test"),
    )

    @Test
    fun `the fixture jar contains exactly the expected class inventory, and the expect class produces no JVM class`() {
        val names = entryNames(jar).filter { it.endsWith(".class") }
        println("[ActualTypeAliasFixtureHygieneTest] MEASURED class inventory: $names")
        assertTrue(
            "kettle/aliasfix/AtomicsKt.class" in names,
            "expected a kettle/aliasfix/AtomicsKt.class (the common-file facade): $names",
        )
        assertTrue(
            "kettle/aliasfix/AtomicsJvmKt.class" in names,
            "expected a kettle/aliasfix/AtomicsJvmKt.class (the jvm-file facade): $names",
        )
        assertFalse(
            names.any { it.startsWith("kettle/aliasfix/AtomicRef") },
            "the expect class AtomicRef must produce NO JVM class of its own: $names",
        )
    }

    @Test
    fun `AtomicRef, Lock and Label are each declared as a KmTypeAlias on the expected facade`() {
        val jvmFacade = readMetadata(jar, "kettle/aliasfix/AtomicsJvmKt.class")
        val commonFacade = readMetadata(jar, "kettle/aliasfix/AtomicsKt.class")
        check(jvmFacade is KotlinClassMetadata.FileFacade) { "AtomicsJvmKt did not read as a FileFacade: $jvmFacade" }
        check(
            commonFacade is KotlinClassMetadata.FileFacade,
        ) { "AtomicsKt did not read as a FileFacade: $commonFacade" }

        val jvmAliasNames = jvmFacade.kmPackage.typeAliases.map { it.name }
        val commonAliasNames = commonFacade.kmPackage.typeAliases.map { it.name }
        println("[ActualTypeAliasFixtureHygieneTest] MEASURED AtomicsJvmKt.typeAliases=$jvmAliasNames")
        println("[ActualTypeAliasFixtureHygieneTest] MEASURED AtomicsKt.typeAliases=$commonAliasNames")

        val atomicRef = jvmFacade.kmPackage.typeAliases.firstOrNull { it.name == "AtomicRef" }
            ?: error("AtomicsJvmKt.kmPackage.typeAliases has no 'AtomicRef' entry: $jvmAliasNames")
        val lock = jvmFacade.kmPackage.typeAliases.firstOrNull { it.name == "Lock" }
            ?: error("AtomicsJvmKt.kmPackage.typeAliases has no 'Lock' entry: $jvmAliasNames")
        val label = commonFacade.kmPackage.typeAliases.firstOrNull { it.name == "Label" }
            ?: error("AtomicsKt.kmPackage.typeAliases has no 'Label' entry: $commonAliasNames")

        println(
            "[ActualTypeAliasFixtureHygieneTest] MEASURED AtomicRef.expandedType=${atomicRef.expandedType.render()}",
        )
        println(
            "[ActualTypeAliasFixtureHygieneTest] MEASURED AtomicRef.typeParameters=${atomicRef.typeParameters.map {
                it.name
            }}",
        )
        println("[ActualTypeAliasFixtureHygieneTest] MEASURED Lock.expandedType=${lock.expandedType.render()}")
        println("[ActualTypeAliasFixtureHygieneTest] MEASURED Label.expandedType=${label.expandedType.render()}")

        assertEquals(
            KmClassifier.Class("java/util/concurrent/atomic/AtomicReference"),
            atomicRef.expandedType.classifier,
            "AtomicRef's expandedType.classifier must be the real java.util.concurrent.atomic.AtomicReference",
        )
        assertEquals(1, atomicRef.typeParameters.size, "AtomicRef must declare exactly one type parameter")
    }

    @Test
    fun `newRef, readRef and jvmRef use-site types are measured and the jvm-file use site carries an abbreviatedType`() {
        val jvmFacade = readMetadata(jar, "kettle/aliasfix/AtomicsJvmKt.class") as KotlinClassMetadata.FileFacade
        val commonFacade = readMetadata(jar, "kettle/aliasfix/AtomicsKt.class") as KotlinClassMetadata.FileFacade

        val newRef = commonFacade.kmPackage.functions.first { it.name == "newRef" }
        val readRefParam = commonFacade.kmPackage.functions
            .first { it.name == "readRef" }
            .valueParameters
            .first()
        val jvmRef = jvmFacade.kmPackage.functions.first { it.name == "jvmRef" }

        val newRefReturn: KmType = newRef.returnType
        val readRefParamType: KmType = readRefParam.type
        val jvmRefReturn: KmType = jvmRef.returnType

        println("[ActualTypeAliasFixtureHygieneTest] MEASURED newRef.returnType=${newRefReturn.render()}")
        println("[ActualTypeAliasFixtureHygieneTest] MEASURED readRef.param.type=${readRefParamType.render()}")
        println("[ActualTypeAliasFixtureHygieneTest] MEASURED jvmRef.returnType=${jvmRefReturn.render()}")

        val commonUseSiteAbbreviated =
            newRefReturn.abbreviatedType?.classifier == KmClassifier.TypeAlias("kettle/aliasfix/AtomicRef") &&
                readRefParamType.abbreviatedType?.classifier == KmClassifier.TypeAlias("kettle/aliasfix/AtomicRef")
        println(
            "[ActualTypeAliasFixtureHygieneTest] FIX-COMMON-USE-SITE-ABBREVIATED candidate=$commonUseSiteAbbreviated",
        )

        assertEquals(
            KmClassifier.TypeAlias("kettle/aliasfix/AtomicRef"),
            jvmRefReturn.abbreviatedType?.classifier,
            "the jvm-file jvmRef return type must carry abbreviatedType.classifier == TypeAlias(kettle/aliasfix/AtomicRef)",
        )
    }

    @Test
    fun `newLock, labelOf and names use sites are measured`() {
        val jvmFacade = readMetadata(jar, "kettle/aliasfix/AtomicsJvmKt.class") as KotlinClassMetadata.FileFacade
        val commonFacade = readMetadata(jar, "kettle/aliasfix/AtomicsKt.class") as KotlinClassMetadata.FileFacade

        val newLockReturn = jvmFacade.kmPackage.functions
            .first { it.name == "newLock" }
            .returnType
        val labelOfReturn = commonFacade.kmPackage.functions
            .first { it.name == "labelOf" }
            .returnType
        val namesReturn = commonFacade.kmPackage.functions
            .first { it.name == "names" }
            .returnType

        println("[ActualTypeAliasFixtureHygieneTest] MEASURED newLock.returnType=${newLockReturn.render()}")
        println("[ActualTypeAliasFixtureHygieneTest] MEASURED labelOf.returnType=${labelOfReturn.render()}")
        println("[ActualTypeAliasFixtureHygieneTest] MEASURED names.returnType=${namesReturn.render()}")

        assertEquals(
            KmClassifier.TypeAlias("kettle/aliasfix/Lock"),
            newLockReturn.abbreviatedType?.classifier,
            "newLock's return type must carry abbreviatedType.classifier == TypeAlias(kettle/aliasfix/Lock)",
        )
        assertEquals(
            KmClassifier.TypeAlias("kettle/aliasfix/Label"),
            labelOfReturn.abbreviatedType?.classifier,
            "labelOf's return type must carry abbreviatedType.classifier == TypeAlias(kettle/aliasfix/Label)",
        )
        assertEquals(
            KmClassifier.Class("kotlin/String"),
            labelOfReturn.classifier,
            "labelOf's return type must stay expanded to kotlin/String underneath the Label abbreviation",
        )

        println(
            "[ActualTypeAliasFixtureHygieneTest] FIX-STDLIB-ARRAYLIST candidate classifier=" +
                "${namesReturn.classifier.render()} abbreviation=${namesReturn.abbreviatedType?.classifier?.render()}",
        )
        assertEquals(
            KmClassifier.TypeAlias("kotlin/collections/ArrayList"),
            namesReturn.abbreviatedType?.classifier,
            "the stdlib ArrayList alias (declared OUTSIDE this jar) must still abbreviate to kotlin/collections/ArrayList",
        )
    }
}
