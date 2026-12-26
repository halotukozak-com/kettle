package kettle.dollar

object ObjectHost {
    class `$inObject`(val value: String) {
        fun describe(): String = "object:$value"
    }
}

class ClassHost {
    class `$a$b`(val value: String) {
        fun describe(): String = "multi:$value"
    }
}

fun makeInObject(value: String): ObjectHost.`$inObject` = ObjectHost.`$inObject`(value)

fun describeMulti(inner: ClassHost.`$a$b`): String = inner.describe()
