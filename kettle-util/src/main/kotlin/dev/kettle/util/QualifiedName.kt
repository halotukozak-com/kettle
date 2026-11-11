package dev.kettle.util

/** `packageName.simpleName`, or [simpleName] alone when the declaration is in the root package. */
fun qualifiedName(packageName: NonEmptyString?, simpleName: NonEmptyString): NonEmptyString = packageName dot simpleName
