package halotukozak.kettle.plugin.support

import org.jetbrains.kotlin.config.KotlinCompilerVersion

private val compilerVersion: Pair<Int, Int> =
    KotlinCompilerVersion.getVersion()!!.split('.').let { (major, minor) -> major.toInt() to minor.toInt() }

/** True when the running kotlinc is [major].[minor] or newer. */
internal fun compilerAtLeast(major: Int, minor: Int): Boolean =
    compilerVersion.first > major || (compilerVersion.first == major && compilerVersion.second >= minor)

/**
 * Measured through the test harness on 1.9.25 .. 2.4.21: up to 2.2 interface default bodies and `$default` bridges
 * live in `DefaultImpls`; from 2.3 the interface hosts them.
 */
internal val jvmDefaultAllIsCompilerDefault: Boolean = compilerAtLeast(2, 3)
