package halotukozak.kettle.model.scala3

import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.plus
import halotukozak.kettle.util.replaceFirstChar

/** Kotlin's own JavaBean-style getter-method convention for a property named [propertyName]. A
 *  name already shaped like `isValid` (its 3rd char not lowercase) keeps its own name verbatim --
 *  kotlinc never double-prefixes it to `getIsValid`. */
public fun kotlinGetterName(propertyName: NonEmptyString): NonEmptyString = if (startsWithIsPrefix(propertyName)) {
    propertyName
} else {
    NES("get") + propertyName.replaceFirstChar { it.uppercaseChar() }
}

/** Kotlin's setter-method name for a property named [propertyName]: `isValid` keeps its `is` stem, as `setValid`. */
public fun kotlinSetterName(propertyName: NonEmptyString): NonEmptyString = if (startsWithIsPrefix(propertyName)) {
    NES("set" + propertyName.substring(2))
} else {
    NES("set") + propertyName.replaceFirstChar { it.uppercaseChar() }
}

public fun startsWithIsPrefix(name: NonEmptyString): Boolean =
    name.startsWith("is") && name.length > 2 && name[2] !in 'a'..'z'
