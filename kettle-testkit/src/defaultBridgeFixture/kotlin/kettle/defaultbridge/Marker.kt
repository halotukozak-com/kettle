package kettle.defaultbridge

// Phase 39 / DEFAULTBRIDGE-01: mirrors kotlinx-datetime's real `OverloadMarker` ABI shape exactly
// (39-RESEARCH.md's own measured ground truth) -- a private constructor plus an INTERNAL-visibility
// (module-name-mangled at the JVM level) singleton accessor, architecturally unobtainable from outside
// this module.
class Marker private constructor() {
    companion object {
        internal val INSTANCE: Marker = Marker()
    }
}
