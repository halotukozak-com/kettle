package kettle.defaultbridge

// Mirrors kotlinx-datetime's real `OverloadMarker` ABI shape exactly (measured ground truth) -- a
// private constructor plus an INTERNAL-visibility (module-name-mangled at the JVM level) singleton
// accessor, architecturally unobtainable from outside this module.
class Marker private constructor() {
    companion object {
        internal val INSTANCE: Marker = Marker()
    }
}
