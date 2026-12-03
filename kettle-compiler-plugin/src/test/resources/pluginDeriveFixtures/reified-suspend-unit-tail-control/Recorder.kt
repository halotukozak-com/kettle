package kettle.sample.unittail

suspend fun record(label: String) {
    check(label.isNotEmpty())
}

suspend inline fun <reified T> recordKind(x: Any?) = record((x is T).toString())
