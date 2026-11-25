package kettle.sample

@Deprecated("kept for the annotation holder")
val Int.annotated: Int
    get() = this + 1
