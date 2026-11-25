package kettle.sample

class Rejected(val reason: String) : Throwable(reason)

class Wrapped(val label: String, cause: Throwable) : Throwable("wrapped " + label, cause)

fun reject(reason: String): Nothing = throw Rejected(reason)

fun wrap(label: String, cause: Throwable): Nothing = throw Wrapped(label, cause)
