package kettle.sample

@JvmInline
value class UserId(val raw: String)

suspend fun userOf(raw: String): UserId = UserId(raw + "!")

suspend fun otherReferenceReturnFixtureFunction(): Int = 1
