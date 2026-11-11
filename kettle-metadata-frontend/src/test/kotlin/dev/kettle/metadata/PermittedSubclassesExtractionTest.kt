package dev.kettle.metadata

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.util.NES
import dev.kettle.util.replace
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Proves the consumer-path extractor carries the real JVM `PermittedSubclasses` attribute on
 * `KClassDecl`, cross-checked against `@Metadata`'s own sealed-subclass list.
 */
class PermittedSubclassesExtractionTest {
    @Test
    fun `Shape class carries a JVM 17+ major version and a non-empty raw PermittedSubclasses attribute`() {
        val node = classNodeOf(dataEnumEntry("kettle/dataenum/Shape.class"))
        val majorVersion = node.version and 0xFFFF

        withClue("expected class major version >= 61 (JVM 17+)") { majorVersion shouldBeGreaterThanOrEqual 61 }
        withClue("expected a non-empty raw PermittedSubclasses attribute on Shape.class") {
            node.permittedSubclasses.orEmpty().shouldNotBeEmpty()
        }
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

        shape.permittedSubclasses.toSet() shouldBe rawShape
        polygon.permittedSubclasses.toSet() shouldBe rawPolygon

        val metadataShape = shape.sealedSubclasses.map { it.type.internalName() }.toSet()
        val metadataPolygon = polygon.sealedSubclasses.map { it.type.internalName() }.toSet()

        shape.permittedSubclasses.toSet() shouldBe metadataShape
        polygon.permittedSubclasses.toSet() shouldBe metadataPolygon
    }

    @Test
    fun `Money (not sealed) extracts with an empty permittedSubclasses`() {
        val result = MetadataModuleExtractor.extractFrom(dataEnumSealedFixtureJar, [kotlinStdlibJar])
        val money = classNamed(result, "Money")

        money.permittedSubclasses.shouldBeEmpty()
    }

    @Test
    fun `nested sealed Tree extracts permittedSubclasses as the dollar-joined internal names of its nested children`() {
        val result = MetadataModuleExtractor.extractFrom(nestedClassifierFixtureJar, [kotlinStdlibJar])
        val tree = classNamed(result, "Tree")

        tree.permittedSubclasses.toSet() shouldBe setOf($$"kettle/nested/Tree$Leaf", $$"kettle/nested/Tree$Branch")
    }

    @Test
    fun `constructing a non-sealed KClassDecl with a non-empty permittedSubclasses throws`() {
        shouldThrow<IllegalArgumentException> {
            KClassDecl(
                packageName = NES("kettle.sample"),
                simpleName = NES("NotSealed"),
                shape = KPlainClass(isSealed = false, permittedSubclasses = ["a/B"]),
            )
        }
    }

    /** `packageName.replace('.', '/') + "/" + simpleName.replace('.', '$')`, matching the JVM internal name
     * a dot-nested `KTypeRef.simpleName` (e.g. `"Tree.Leaf"`) refers to. */
    private fun KTypeRef.internalName(): String = (packageName?.let { "${it.replace('.', '/')}/" } ?: "") +
        simpleName.replace('.', '$')
}
