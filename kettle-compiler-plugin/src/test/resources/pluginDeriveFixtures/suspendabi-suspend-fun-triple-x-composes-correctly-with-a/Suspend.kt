package kettle.sample

interface Logger { fun log(msg: String) }

suspend fun answer(): Int = 42

suspend fun greetString(): String = "hi"

suspend fun triple(x: Int): Int = x * 3

context(logger: Logger)
suspend fun greetSuspend(name: String): String {
    logger.log("hi " + name)
    return "hello " + name
}
