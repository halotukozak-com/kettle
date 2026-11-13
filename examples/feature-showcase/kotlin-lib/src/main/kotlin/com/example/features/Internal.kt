@file:Suppress("ktlint:standard:filename")

package com.example.features

// `internal` visibility. `KotlinToScala3Mapper` filters every
// declaration list to `PUBLIC` only -- an `internal` member is absent from Kettle-emitted TASTY entirely
// (cleaner than raw Kotlin bytecode, which compiles `internal` to a public-with-mangled-name method visible
// to any JVM caller). Widget's `internalMethod()` genuinely cannot be referenced from Main.scala; only
// `publicMethod()`, which calls it internally, is visible.

class Widget(val label: String) {
    fun publicMethod(): String = "widget:$label:" + internalMethod()

    internal fun internalMethod(): String = "internal-detail"
}
