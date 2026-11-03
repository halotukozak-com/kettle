package dev.kettle.metadata

import dev.kettle.model.intermediate.KTypeAbbreviation
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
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
        val jvmFile = result.module.files.single { it.fileName == Name("AtomicsJvm.kt") }
        val jvmRef = jvmFile.topLevelFunctions.single { it.name == Name("jvmRef") }

        assertEquals(Name("java.util.concurrent.atomic"), jvmRef.returnType.packageName)
        assertEquals(Name("AtomicReference"), jvmRef.returnType.simpleName)
        assertEquals(
            KTypeAbbreviation(Name("kettle.aliasfix"), Name("AtomicRef"), [KTypeRef.typeParameter(Name("T"))], Name("AtomicsJvm")),
            jvmRef.returnType.abbreviation,
        )
    }

    @Test
    fun `newRef return type at the common use site also carries the AtomicRef abbreviation`() {
        val result = extractFixture()
        val commonFile = result.module.files.single { it.fileName == Name("Atomics.kt") }
        val newRef = commonFile.topLevelFunctions.single { it.name == Name("newRef") }

        assertEquals(Name("java.util.concurrent.atomic"), newRef.returnType.packageName)
        assertEquals(Name("AtomicReference"), newRef.returnType.simpleName)
        assertEquals(
            KTypeAbbreviation(
                packageName = Name("kettle.aliasfix"),
                simpleName = Name("AtomicRef"),
                typeArguments = [KTypeRef.typeParameter(Name("T"))],
                facadeBaseName = Name("AtomicsJvm"),
            ),
            newRef.returnType.abbreviation,
        )
    }

    @Test
    fun `readRef parameter type at the common use site also carries the AtomicRef abbreviation`() {
        val result = extractFixture()
        val commonFile = result.module.files.single { it.fileName == Name("Atomics.kt") }
        val readRef = commonFile.topLevelFunctions.single { it.name == Name("readRef") }
        val paramType = readRef.valueParameters.single().type

        assertEquals(Name("java.util.concurrent.atomic"), paramType.packageName)
        assertEquals(Name("AtomicReference"), paramType.simpleName)
        assertEquals(
            KTypeAbbreviation(
                packageName = Name("kettle.aliasfix"),
                simpleName = Name("AtomicRef"),
                typeArguments = [KTypeRef.typeParameter(Name("T"))],
                facadeBaseName = Name("AtomicsJvm"),
            ),
            paramType.abbreviation,
        )
    }

    @Test
    fun `newLock return type stays expanded to ReentrantLock and carries the Lock abbreviation`() {
        val result = extractFixture()
        val jvmFile = result.module.files.single { it.fileName == Name("AtomicsJvm.kt") }
        val newLock = jvmFile.topLevelFunctions.single { it.name == Name("newLock") }

        assertEquals(Name("java.util.concurrent.locks"), newLock.returnType.packageName)
        assertEquals(Name("ReentrantLock"), newLock.returnType.simpleName)
        assertEquals(
            KTypeAbbreviation(
                packageName = Name("kettle.aliasfix"),
                simpleName = Name("Lock"),
                typeArguments = [],
                facadeBaseName = Name("AtomicsJvm"),
            ),
            newLock.returnType.abbreviation,
        )
    }

    @Test
    fun `labelOf return type stays expanded to String and carries no abbreviation -- an ordinary Kotlin alias`() {
        val result = extractFixture()
        val commonFile = result.module.files.single { it.fileName == Name("Atomics.kt") }
        val labelOf = commonFile.topLevelFunctions.single { it.name == Name("labelOf") }

        assertEquals(Name("kotlin"), labelOf.returnType.packageName)
        assertEquals(Name("String"), labelOf.returnType.simpleName)
        assertNull(labelOf.returnType.abbreviation)
    }

    @Test
    fun `names return type carries no abbreviation -- the stdlib ArrayList alias is declared outside this jar`() {
        val result = extractFixture()
        val commonFile = result.module.files.single { it.fileName == Name("Atomics.kt") }
        val names = commonFile.topLevelFunctions.single { it.name == Name("names") }

        // Pre-change value, recorded here per this task's own behavior spec: `ArrayList<String>`'s expanded
        // identity is untouched by this plan either way -- only `abbreviation` is new, and it stays null for
        // a stdlib-declared alias.
        assertEquals(Name("java.util"), names.returnType.packageName)
        assertEquals(Name("ArrayList"), names.returnType.simpleName)
        assertNull(names.returnType.abbreviation)
    }

    @Test
    fun `AtomicRef and Lock KTypeAliasDecls expand to a platform class, Label does not`() {
        val result = extractFixture()
        val jvmFile = result.module.files.single { it.fileName == Name("AtomicsJvm.kt") }
        val commonFile = result.module.files.single { it.fileName == Name("Atomics.kt") }

        val atomicRef = jvmFile.topLevelTypeAliases.single { it.name == Name("AtomicRef") }
        val lock = jvmFile.topLevelTypeAliases.single { it.name == Name("Lock") }
        val label = commonFile.topLevelTypeAliases.single { it.name == Name("Label") }

        assertEquals(listOf("T"), atomicRef.typeParameterNames)
        assertTrue(atomicRef.expandsToPlatformClass)
        assertTrue(lock.expandsToPlatformClass)
        assertFalse(label.expandsToPlatformClass)
    }

    @Test
    fun `diagnostics contain no unresolved-classifier entry naming AtomicReference or ReentrantLock`() {
        val result = extractFixture()

        val offenders = result.diagnostics.filter {
            it.reason.contains("unresolved classifier") &&
                (it.subject.contains("AtomicReference") || it.subject.contains("ReentrantLock"))
        }
        assertTrue(offenders.isEmpty(), "unexpected unresolved-classifier diagnostics: $offenders")
    }
}
