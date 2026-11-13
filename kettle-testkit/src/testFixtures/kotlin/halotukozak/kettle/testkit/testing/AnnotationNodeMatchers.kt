package halotukozak.kettle.testkit.testing

import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.should
import io.kotest.matchers.types.shouldBeInstanceOf
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode

private const val METADATA_DESCRIPTOR = "Lkotlin/Metadata;"

private fun AnnotationNode.valueKeys(): List<String> =
    values.orEmpty().filterIndexed { index, _ -> index % 2 == 0 }.map { it.toString() }

private fun AnnotationNode.valueOf(key: String): Any? {
    val flat = values.orEmpty()
    val index = (0 until flat.size / 2).firstOrNull { flat[it * 2] == key } ?: return null
    return flat[index * 2 + 1]
}

/** The annotation stores a value under [key]. */
fun haveAnnotationValue(key: String): Matcher<AnnotationNode> = Matcher { node ->
    MatcherResult(
        node.valueOf(key) != null,
        { "annotation ${node.desc} should have a value for key '$key' but its keys were: ${node.valueKeys()}" },
        { "annotation ${node.desc} should not have a value for key '$key'" },
    )
}

/** The class carries a runtime-visible annotation with descriptor [descriptor]. */
fun haveVisibleAnnotation(descriptor: String): Matcher<ClassNode> = Matcher { node ->
    MatcherResult(
        node.visibleAnnotations.orEmpty().any { it.desc == descriptor },
        {
            "${node.name} should carry the visible annotation $descriptor but carried: " +
                node.visibleAnnotations.orEmpty().map { it.desc }
        },
        { "${node.name} should not carry the visible annotation $descriptor" },
    )
}

/** Asserts the annotation stores a value under [key] and returns it. */
infix fun AnnotationNode.shouldHaveValue(key: String): Any {
    this should haveAnnotationValue(key)
    return valueOf(key).shouldNotBeNull()
}

/** Asserts the class carries the visible annotation [descriptor] and returns its node. */
infix fun ClassNode.shouldHaveVisibleAnnotation(descriptor: String): AnnotationNode {
    this should haveVisibleAnnotation(descriptor)
    return visibleAnnotations.orEmpty().firstOrNull { it.desc == descriptor }.shouldNotBeNull()
}

/** The `mv` array of the class's `@kotlin.Metadata`; fails when the annotation or the key is absent. */
fun ClassNode.metadataVersion(): List<Int> {
    val raw = (this shouldHaveVisibleAnnotation METADATA_DESCRIPTOR) shouldHaveValue "mv"
    return raw.shouldBeInstanceOf<List<*>>().map { it.shouldBeInstanceOf<Int>() }
}
