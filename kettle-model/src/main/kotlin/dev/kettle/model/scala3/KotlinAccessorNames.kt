package dev.kettle.model.scala3

import dev.kettle.util.NES
import dev.kettle.util.NonEmptyString
import dev.kettle.util.plus
import dev.kettle.util.replaceFirstChar

/** Kotlin's own JavaBean-style getter-method convention for a property named [propertyName]. A
 *  name already shaped like `isValid` (its 3rd char not lowercase) keeps its own name verbatim --
 *  kotlinc never double-prefixes it to `getIsValid`. */
fun kotlinGetterName(propertyName: NonEmptyString): NonEmptyString = if (startsWithIsPrefix(propertyName)) {
    propertyName
} else {
    NES("get") + propertyName.replaceFirstChar { it.uppercaseChar() }
}

fun startsWithIsPrefix(name: NonEmptyString): Boolean =
    name.startsWith("is") && name.length > 2 && name[2] !in 'a'..'z'
