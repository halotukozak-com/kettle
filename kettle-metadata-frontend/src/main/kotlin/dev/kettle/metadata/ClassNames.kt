package dev.kettle.metadata

import dev.kettle.util.Name
import dev.kettle.util.replace
import dev.kettle.util.substring
import kotlin.metadata.ClassName

internal data class SplitClassName(val packageName: Name?, val simpleName: Name)

/**
 * Splits a metadata [ClassName] on its last `/`. The simple name stays dot-qualified for a nested class
 * (`"Outer.Companion"`), which is the shape a type reference needs; a declaration's own bare simple name is
 * `simpleName.substringAfterLast('.')`.
 */
internal fun splitClassName(name: ClassName): SplitClassName {
    val qualified = Name(name)
    val slash = qualified.lastIndexOf('/')
    return if (slash < 0) {
        SplitClassName(null, qualified)
    } else {
        SplitClassName(qualified.substring(0, slash).replace('/', '.'), qualified.substring(slash + 1))
    }
}
