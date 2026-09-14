package kettle.defaultbridge

class Zone(val id: String)

// Phase 39 / DEFAULTBRIDGE-01: the real trigger shape -- an EXTENSION function with a trailing default
// parameter typed as the architecturally-unobtainable Marker (mirrors kotlinx-datetime's own
// `TimeZoneKt.atStartOfDayIn`/`toInstant` shape).
fun Zone.describe(
    prefix: String,
    marker: Marker = Marker.INSTANCE,
): String = "$prefix:$id"

// Negative control: an ordinary, NON-extension function with a trailing default -- already callable
// today via the unchanged DEFARG-01/02/03 mechanism. Must keep working unchanged.
fun describePlain(
    prefix: String,
    suffix: String = "!",
): String = "$prefix$suffix"
