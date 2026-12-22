package kettle.sample

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

class Pinger {
    var millis: Long = 5
}

var Pinger.interval: Duration?
    get() = millis.takeIf { it >= 0 }?.milliseconds
    set(value) {
        millis = value?.inWholeMilliseconds ?: -1
    }
