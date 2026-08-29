package com.example.features

// JVM Interop Pain Points table, row 7: context PARAMETERS (`context(name: Type)`, Kotlin's stable
// construct -- not the deprecated unnamed context-receiver syntax) map to an ordinary Scala 3 `using`-clause
// method (`def f(using logger: Logger): R`), callable both by implicit `given` auto-supply and explicit
// `f(using x)` application. Shape mirrors `ContextParameterAcceptanceTest`'s proven top-level fixture.

class Logger {
    val seen = StringBuilder()

    fun log(message: String) {
        seen.append(message)
    }
}

context(logger: Logger)
fun greetWithLog(name: String): String {
    logger.log("greeting $name")
    return "hello $name"
}
