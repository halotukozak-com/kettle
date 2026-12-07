package halotukozak.kettle.plugin.compat

import java.util.ServiceLoader

/** A Kotlin compiler version, reduced to the numbers that order versions; pre-release and IDE suffixes are dropped. */
public data class CompilerVersion(
    val major: Int,
    val minor: Int,
    val patch: Int
) : Comparable<CompilerVersion> {
    override fun compareTo(other: CompilerVersion): Int =
        compareValuesBy(this, other, { it.major }, { it.minor }, { it.patch })

    override fun toString(): String = "$major.$minor.$patch"

    public companion object {
        private val NUMBERS = Regex("""^(\d+)\.(\d+)(?:\.(\d+))?""")

        /** `2.3.21`, `2.5.0-Beta2` and `2.4.20-dev-1234` read as their release numbers; anything else is `null`. */
        public fun parse(text: String): CompilerVersion? =
            NUMBERS.find(text.trim())?.destructured?.let { (major, minor, patch) ->
                CompilerVersion(major.toInt(), minor.toInt(), patch.ifEmpty { "0" }.toInt())
            }
    }
}

/** Finds the [KettleCompat] for the Kotlin compiler this plugin is running in. */
public object KettleCompats {
    /** The compiler writes its version here, in every Kotlin line. */
    private const val VERSION_RESOURCE = "META-INF/compiler.version"

    public val current: KettleCompat by lazy {
        val loader = KettleCompat::class.java.classLoader
        resolve(
            runningVersion(loader),
            ServiceLoader.load(KettleCompat.Factory::class.java, loader).toList(),
        ).create()
    }

    /** The factory with the highest `minVersion` that [version] reaches. */
    public fun resolve(version: CompilerVersion, factories: List<KettleCompat.Factory>): KettleCompat.Factory =
        factories
            .filter { it.minVersion <= version }
            .maxByOrNull { it.minVersion }
            ?: error(
                "Kettle: this build of the plugin supports Kotlin " +
                    "${factories.minOfOrNull { it.minVersion }} and newer, but the compiler is $version",
            )

    private fun runningVersion(loader: ClassLoader?): CompilerVersion {
        val text = loader?.getResourceAsStream(VERSION_RESOURCE)?.use { it.readBytes().decodeToString() }
            ?: error("Kettle: the compiler classpath has no $VERSION_RESOURCE, so its Kotlin version is unknown")
        return CompilerVersion.parse(text) ?: error("Kettle: cannot read a Kotlin version from '$text'")
    }
}
