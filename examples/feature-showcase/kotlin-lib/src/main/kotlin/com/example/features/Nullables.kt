package com.example.features

// Extended Fidelity table: FIDELITY-03, nullable types (`T?`). Scala 3's DEFAULT compilation mode (no
// `-Yexplicit-nulls`) has no type-level null tracking at all, so a reference type needs no `T | Null`
// distinction -- `null` passed where Kotlin expects a non-null `String` is still safely rejected by
// Kotlin's own compiled `Intrinsics.checkNotNullParameter`. A nullable PRIMITIVE (`Int?`) boxes to its real
// `java.lang.Integer`-style wrapper class.

fun greetNullable(name: String?): String = "hello " + (name ?: "nobody")

fun greetNonNull(name: String): String = "hello $name"

fun findEven(x: Int): Int? = if (x % 2 == 0) x else null
