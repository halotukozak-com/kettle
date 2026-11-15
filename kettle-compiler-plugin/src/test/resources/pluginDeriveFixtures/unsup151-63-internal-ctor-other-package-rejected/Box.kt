package kettle.sample

@JvmInline
value class UserId internal constructor(val v: String)

@JvmInline
value class Count internal constructor(val n: Int)

fun describe(id: UserId): String = "id:" + id.v
