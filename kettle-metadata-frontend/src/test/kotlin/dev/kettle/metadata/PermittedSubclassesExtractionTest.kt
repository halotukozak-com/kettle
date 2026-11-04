package dev.kettle.metadata

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Proves the consumer-path extractor carries the real JVM `PermittedSubclasses` attribute on
 * `KClassDecl`, cross-checked against `@Metadata`'s own sealed-subclass list.
 */
class PermittedSubclassesExtractionTest {
    private fun classNamed(result: MetadataExtractionResult, simpleName: String) = result.module.files
        .flatMap { it.classes }
        .single { it.simpleName == Name(simpleName) }

    @Test
    fun `Shape class carries a JVM 17+ major version and a non-empty raw PermittedSubclasses attribute`() {
        val node = classNodeOf(dataEnumEntry("kettle/dataenum/Shape.class"))
        val majorVersion = node.version and 0xFFFF

        assertTrue(majorVersion >= 61, "expected class major version >= 61 (JVM 17+), got $majorVersion")
        assertTrue(
            node.permittedSubclasses.orEmpty().isNotEmpty(),
            "expected a non-empty raw PermittedSubclasses attribute on Shape.class",
        )
    }

    @Test
    fun `extracted Shape and Polygon permittedSubclasses match both the raw attribute and translated @Metadata children`() {
        val result = MetadataModuleExtractor.extractFrom(dataEnumSealedFixtureJar, [kotlinStdlibJar])
        val shape = classNamed(result, "Shape")
        val polygon = classNamed(result, "Polygon")

        val rawShape = classNodeOf(dataEnumEntry("kettle/dataenum/Shape.class")).permittedSubclasses.orEmpty().toSet()
        val rawPolygon = classNodeOf(
            dataEnumEntry("kettle/dataenum/Polygon.class"),
        ).permittedSubclasses.orEmpty().toSet()

        assertEquals(rawShape, shape.permittedSubclasses.toSet())
        assertEquals(rawPolygon, polygon.permittedSubclasses.toSet())

        val metadataShape = shape.sealedSubclasses.map { it.type.internalName() }.toSet()
        val metadataPolygon = polygon.sealedSubclasses.map { it.type.internalName() }.toSet()

        assertEquals(metadataShape, shape.permittedSubclasses.toSet())
        assertEquals(metadataPolygon, polygon.permittedSubclasses.toSet())
    }

    @Test
    fun `Money (not sealed) extracts with an empty permittedSubclasses`() {
        val result = MetadataModuleExtractor.extractFrom(dataEnumSealedFixtureJar, [kotlinStdlibJar])
        val money = classNamed(result, "Money")

        assertTrue(
            money.permittedSubclasses.isEmpty(),
            "expected Money.permittedSubclasses empty, got ${money.permittedSubclasses}",
        )
    }

    @Test
    fun `nested sealed Tree extracts permittedSubclasses as the dollar-joined internal names of its nested children`() {
        val result = MetadataModuleExtractor.extractFrom(nestedClassifierFixtureJar, [kotlinStdlibJar])
        val tree = classNamed(result, "Tree")

        assertEquals(
            setOf($$"kettle/nested/Tree$Leaf", $$"kettle/nested/Tree$Branch"),
            tree.permittedSubclasses.toSet(),
        )
    }

    @Test
    fun `constructing a non-sealed KClassDecl with a non-empty permittedSubclasses throws`() {
        assertThrows(IllegalArgumentException::class.java) {
            KClassDecl(
                packageName = Name("kettle.sample"),
                simpleName = Name("NotSealed"),
                shape = KPlainClass(isSealed = false, permittedSubclasses = ["a/B"]),
            )
        }
    }

    /** `packageName.replace('.', '/') + "/" + simpleName.replace('.', '$')`, matching the JVM internal name
     * a dot-nested `KTypeRef.simpleName` (e.g. `"Tree.Leaf"`) refers to. */
    private fun dev.kettle.model.intermediate.KTypeRef.internalName(): String =
        (packageName?.toString()?.let { "${it.replace('.', '/')}/" } ?: "") +
            simpleName.toString().replace('.', '$')
}
