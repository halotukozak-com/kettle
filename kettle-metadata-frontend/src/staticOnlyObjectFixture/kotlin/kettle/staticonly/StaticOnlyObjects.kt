package kettle.staticonly

/**
 * Every member is `@JvmStatic` -- confirmed by `javap -p` (this phase's own research session) to compile
 * with ZERO instance-dispatchable twin for either member; only the private no-arg constructor stays
 * non-static. Generalizes koin-core's `KoinJavaComponent` shape beyond that one real library.
 */
object StaticOnlyObject {
    @JvmStatic
    fun greet(name: String): String = "hello, $name"

    @JvmStatic
    fun answer(): Int = 42
}

/**
 * Per-member-granularity control: ONE `@JvmStatic` member (static-only) and one ordinary member (a real
 * instance method) on the SAME object -- proves the fix is member-level, not object-level.
 */
object MixedStaticAndInstanceObject {
    @JvmStatic
    fun staticOnly(): Int = 1

    fun ordinary(): Int = 2
}

/**
 * Companion stability control: a companion's own `@JvmStatic` member always keeps a real, non-static
 * instance method on the companion's own class file (`@JvmStatic override fun` is rejected by kotlinc
 * entirely, so no override can ever be static-only, confirmed this session) -- proves the widened
 * extractor condition does not regress the companion shape.
 */
class CompanionJvmStaticHost {
    companion object {
        @JvmStatic
        fun create(): CompanionJvmStaticHost = CompanionJvmStaticHost()
    }
}
