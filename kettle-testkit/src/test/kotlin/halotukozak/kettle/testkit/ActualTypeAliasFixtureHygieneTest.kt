package halotukozak.kettle.testkit

import halotukozak.kettle.metadata.MetadataReader
import halotukozak.kettle.metadata.metadataAnnotation
import halotukozak.kettle.metadata.toKotlinMetadata
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import java.nio.file.Path
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmType
import kotlin.metadata.jvm.KotlinClassMetadata

/** Reads one `.class` entry's `@Metadata` as a [KotlinClassMetadata], failing loudly if there is none. */
private fun readMetadata(jar: Path, entry: String): KotlinClassMetadata {
    val node = MetadataReader.classNodeOf(classBytes(jar, entry))
    val ann = withClue("$entry in $jar carries no @kotlin.Metadata") {
        node.metadataAnnotation()?.toKotlinMetadata().shouldNotBeNull()
    }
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
        withClue("kettle.actualTypeAliasFixture.jar is not set -- run via Gradle: ./gradlew :kettle-testkit:test") {
            System.getProperty("kettle.actualTypeAliasFixture.jar").shouldNotBeNull()
        },
    )

    @Test
    fun `the fixture jar contains exactly the expected class inventory, and the expect class produces no JVM class`() {
        val names = ZipFile(jar.toFile()).classFiles().names
        println("[ActualTypeAliasFixtureHygieneTest] MEASURED class inventory: $names")
        names shouldContain "kettle/aliasfix/AtomicsKt.class"
        names shouldContain "kettle/aliasfix/AtomicsJvmKt.class"
        names.filter { it.startsWith("kettle/aliasfix/AtomicRef") }.shouldBeEmpty()
    }

    @Test
    fun `AtomicRef, Lock and Label are each declared as a KmTypeAlias on the expected facade`() {
        val jvmFacade = readMetadata(jar, "kettle/aliasfix/AtomicsJvmKt.class")
        val commonFacade = readMetadata(jar, "kettle/aliasfix/AtomicsKt.class")
        jvmFacade.shouldBeInstanceOf<KotlinClassMetadata.FileFacade>()
        commonFacade.shouldBeInstanceOf<KotlinClassMetadata.FileFacade>()

        val jvmAliasNames = jvmFacade.kmPackage.typeAliases.map { it.name }
        val commonAliasNames = commonFacade.kmPackage.typeAliases.map { it.name }
        println("[ActualTypeAliasFixtureHygieneTest] MEASURED AtomicsJvmKt.typeAliases=$jvmAliasNames")
        println("[ActualTypeAliasFixtureHygieneTest] MEASURED AtomicsKt.typeAliases=$commonAliasNames")

        val atomicRef = withClue("AtomicsJvmKt.kmPackage.typeAliases has no 'AtomicRef' entry: $jvmAliasNames") {
            jvmFacade.kmPackage.typeAliases
                .firstOrNull { it.name == "AtomicRef" }
                .shouldNotBeNull()
        }
        val lock = withClue("AtomicsJvmKt.kmPackage.typeAliases has no 'Lock' entry: $jvmAliasNames") {
            jvmFacade.kmPackage.typeAliases
                .firstOrNull { it.name == "Lock" }
                .shouldNotBeNull()
        }
        val label = withClue("AtomicsKt.kmPackage.typeAliases has no 'Label' entry: $commonAliasNames") {
            commonFacade.kmPackage.typeAliases
                .firstOrNull { it.name == "Label" }
                .shouldNotBeNull()
        }

        println(
            "[ActualTypeAliasFixtureHygieneTest] MEASURED AtomicRef.expandedType=${atomicRef.expandedType.render()}",
        )
        println(
            "[ActualTypeAliasFixtureHygieneTest] MEASURED AtomicRef.typeParameters=${
                atomicRef.typeParameters.map {
                    it.name
                }
            }",
        )
        println("[ActualTypeAliasFixtureHygieneTest] MEASURED Lock.expandedType=${lock.expandedType.render()}")
        println("[ActualTypeAliasFixtureHygieneTest] MEASURED Label.expandedType=${label.expandedType.render()}")

        atomicRef.expandedType.classifier shouldBe
            KmClassifier.Class("java/util/concurrent/atomic/AtomicReference")
        atomicRef.typeParameters shouldHaveSize 1
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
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

        jvmRefReturn.abbreviatedType?.classifier shouldBe KmClassifier.TypeAlias("kettle/aliasfix/AtomicRef")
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

        newLockReturn.abbreviatedType?.classifier shouldBe KmClassifier.TypeAlias("kettle/aliasfix/Lock")
        labelOfReturn.abbreviatedType?.classifier shouldBe KmClassifier.TypeAlias("kettle/aliasfix/Label")
        labelOfReturn.classifier shouldBe KmClassifier.Class("kotlin/String")

        println(
            "[ActualTypeAliasFixtureHygieneTest] FIX-STDLIB-ARRAYLIST candidate classifier=" +
                "${namesReturn.classifier.render()} abbreviation=${namesReturn.abbreviatedType?.classifier?.render()}",
        )
        namesReturn.abbreviatedType?.classifier shouldBe KmClassifier.TypeAlias("kotlin/collections/ArrayList")
    }
}
