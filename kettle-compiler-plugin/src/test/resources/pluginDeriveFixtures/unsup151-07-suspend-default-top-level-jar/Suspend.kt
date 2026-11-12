package kettle.sample

suspend fun greetDefault(name: String, greeting: String = "hello"): String = greeting + ", " + name

suspend fun otherDefaultFixtureFunction(): Int = 1
