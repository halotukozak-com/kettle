package kettle.sample

@JvmInline
value class Hidden private constructor(val v: Int)

@JvmInline
value class Visible(val v: Int)
