package halotukozak.kettle.metadata

import halotukozak.kettle.model.intermediate.KTypeAbbreviation
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import org.junit.jupiter.api.Test
import java.nio.file.Path

/**
 * Proves `MetadataModuleExtractor` records the alias name a use site was
 * written as (`KTypeRef.abbreviation`) for a PLATFORM-CLASS alias the real derived jar itself declares
 * (`AtomicRef`/`Lock`, `kettle.aliasfix.AtomicsJvm.kt`), while an ordinary Kotlin-target alias (`Label`) and
 * a stdlib alias declared OUTSIDE this jar (`ArrayList`) both stay plainly expanded, `abbreviation == null`
 * -- the scoping rule this fix measured and requires. Every reference stays
 * the EXPANDED type underneath; only the extra `abbreviation` field is new.
 */
class AbbreviatedTypeAliasTest {
    private fun extractFixture() =
        MetadataModuleExtractor.extractFrom(Path.of(System.getProperty("kettle.actualTypeAliasFixture.jar")))

    @Test
    fun `jvmRef return type stays expanded to AtomicReference and carries the AtomicRef abbreviation`() {
        val result = extractFixture()
        val jvmFile = result.module.files.single { it.fileName == NES("AtomicsJvm.kt") }
        val jvmRef = jvmFile.topLevelFunctions.single { it.name == NES("jvmRef") }

        jvmRef.returnType.packageName shouldEqual NES("java.util.concurrent.atomic")
        jvmRef.returnType.simpleName shouldEqual NES("AtomicReference")
        jvmRef.returnType.abbreviation shouldEqual
            KTypeAbbreviation(
                NES("kettle.aliasfix"),
                NES("AtomicRef"),
                [KTypeRef.typeParameter(NES("T"))],
                NES("AtomicsJvm"),
            )
    }

    @Test
    fun `newRef return type at the common use site also carries the AtomicRef abbreviation`() {
        val result = extractFixture()
        val commonFile = result.module.files.single { it.fileName == NES("Atomics.kt") }
        val newRef = commonFile.topLevelFunctions.single { it.name == NES("newRef") }

        newRef.returnType.packageName shouldEqual NES("java.util.concurrent.atomic")
        newRef.returnType.simpleName shouldEqual NES("AtomicReference")
        newRef.returnType.abbreviation shouldEqual
            KTypeAbbreviation(
                packageName = NES("kettle.aliasfix"),
                simpleName = NES("AtomicRef"),
                typeArguments = [KTypeRef.typeParameter(NES("T"))],
                facadeBaseName = NES("AtomicsJvm"),
            )
    }

    @Test
    fun `readRef parameter type at the common use site also carries the AtomicRef abbreviation`() {
        val result = extractFixture()
        val commonFile = result.module.files.single { it.fileName == NES("Atomics.kt") }
        val readRef = commonFile.topLevelFunctions.single { it.name == NES("readRef") }
        val paramType = readRef.valueParameters.single().type

        paramType.packageName shouldEqual NES("java.util.concurrent.atomic")
        paramType.simpleName shouldEqual NES("AtomicReference")
        paramType.abbreviation shouldEqual
            KTypeAbbreviation(
                packageName = NES("kettle.aliasfix"),
                simpleName = NES("AtomicRef"),
                typeArguments = [KTypeRef.typeParameter(NES("T"))],
                facadeBaseName = NES("AtomicsJvm"),
            )
    }

    @Test
    fun `newLock return type stays expanded to ReentrantLock and carries the Lock abbreviation`() {
        val result = extractFixture()
        val jvmFile = result.module.files.single { it.fileName == NES("AtomicsJvm.kt") }
        val newLock = jvmFile.topLevelFunctions.single { it.name == NES("newLock") }

        newLock.returnType.packageName shouldEqual NES("java.util.concurrent.locks")
        newLock.returnType.simpleName shouldEqual NES("ReentrantLock")
        newLock.returnType.abbreviation shouldEqual
            KTypeAbbreviation(
                packageName = NES("kettle.aliasfix"),
                simpleName = NES("Lock"),
                typeArguments = [],
                facadeBaseName = NES("AtomicsJvm"),
            )
    }

    @Test
    fun `labelOf return type stays expanded to String and carries no abbreviation -- an ordinary Kotlin alias`() {
        val result = extractFixture()
        val commonFile = result.module.files.single { it.fileName == NES("Atomics.kt") }
        val labelOf = commonFile.topLevelFunctions.single { it.name == NES("labelOf") }

        labelOf.returnType.packageName shouldEqual NES("kotlin")
        labelOf.returnType.simpleName shouldEqual NES("String")
        labelOf.returnType.abbreviation.shouldBeNull()
    }

    @Test
    fun `names return type carries no abbreviation -- the stdlib ArrayList alias is declared outside this jar`() {
        val result = extractFixture()
        val commonFile = result.module.files.single { it.fileName == NES("Atomics.kt") }
        val names = commonFile.topLevelFunctions.single { it.name == NES("names") }

        // Pre-change value, recorded here per this task's own behavior spec: `ArrayList<String>`'s expanded
        // identity is untouched by this plan either way -- only `abbreviation` is new, and it stays null for
        // a stdlib-declared alias.
        names.returnType.packageName shouldEqual NES("java.util")
        names.returnType.simpleName shouldEqual NES("ArrayList")
        names.returnType.abbreviation.shouldBeNull()
    }

    @Test
    fun `AtomicRef and Lock KTypeAliasDecls expand to a platform class, Label does not`() {
        val result = extractFixture()
        val jvmFile = result.module.files.single { it.fileName == NES("AtomicsJvm.kt") }
        val commonFile = result.module.files.single { it.fileName == NES("Atomics.kt") }

        val atomicRef = jvmFile.topLevelTypeAliases.single { it.name == NES("AtomicRef") }
        val lock = jvmFile.topLevelTypeAliases.single { it.name == NES("Lock") }
        val label = commonFile.topLevelTypeAliases.single { it.name == NES("Label") }

        atomicRef.typeParameterNames shouldEqual listOf("T")
        atomicRef.expandsToPlatformClass.shouldBeTrue()
        lock.expandsToPlatformClass.shouldBeTrue()
        label.expandsToPlatformClass.shouldBeFalse()
    }

    @Test
    fun `diagnostics contain no unresolved-classifier entry naming AtomicReference or ReentrantLock`() {
        val result = extractFixture()

        val offenders = result.diagnostics.filter {
            "unresolved classifier" in it.reason &&
                ("AtomicReference" in it.subject || "ReentrantLock" in it.subject)
        }
        offenders.shouldBeEmpty()
    }
}
