package kettle.smoke.none

import kettle.surface.Counter

fun consume(c: Counter): Int = c.count

class Wrapper(val counter: Counter)
