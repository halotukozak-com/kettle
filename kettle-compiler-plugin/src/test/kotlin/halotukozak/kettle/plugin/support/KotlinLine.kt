package halotukozak.kettle.plugin.support

import org.jetbrains.kotlin.config.KotlinCompilerVersion

private val compilerVersion: Pair<Int, Int> =
    KotlinCompilerVersion.getVersion()!!.split('.').let { (major, minor) -> major.toInt() to minor.toInt() }

/** True when the running kotlinc is [major].[minor] or newer. */
internal fun compilerAtLeast(major: Int, minor: Int): Boolean =
    compilerVersion.first > major || (compilerVersion.first == major && compilerVersion.second >= minor)

/** Kotlin 2.2 made `-jvm-default=all` the default; before it, interface default bodies and `$default` bridges live in `DefaultImpls`. */
internal val jvmDefaultAllIsCompilerDefault: Boolean = compilerAtLeast(2, 2)
