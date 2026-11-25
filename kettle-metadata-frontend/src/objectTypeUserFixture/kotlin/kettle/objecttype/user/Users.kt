package kettle.objecttype.user

import kettle.objecttype.lib.Outer
import kettle.objecttype.lib.Plain
import kettle.objecttype.lib.Registry

fun Registry.describe(suffix: String): String = label + suffix

fun use(
    r: Registry,
    i: Outer.Inner,
    c: Outer.Companion,
    p: Plain
): String = r.label + i.tag + c.kind + p

class Holder {
    fun take(r: Registry): String = r.label

    fun takeInner(i: Outer.Inner): String = i.tag

    fun give(): Registry = Registry
}
