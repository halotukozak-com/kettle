package kettle.extctx

class Describer(val prefix: String) {
    context(logger: Logger)
    inline fun <reified T> describeMember(): String = "$prefix ${logger.tag()} ${object : TypeToken<T>() {}.type}"
}
