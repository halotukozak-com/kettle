package kettle.mutableobj

/**
 * Every member mutable -- generalizes kotlin-logging's own `KotlinLoggingConfiguration.loggerFactory` shape
 * beyond that one real library.
 */
object MutableObjectFixture {
    var x: Int = 0
}

/**
 * Per-member control: ONE mutable member and one immutable member on the SAME object -- proves the fix is
 * member-level (gated on `isMutable`), not object-level, and that an immutable value never spuriously gets
 * a setter.
 */
object MixedMutableAndImmutableObjectFixture {
    var mutable: Int = 0
    val immutable: Int = 1
}
