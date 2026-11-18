package kettle.sample

val <T : Comparable<T>> T.selfEqual: Boolean
    get() = compareTo(this) == 0
