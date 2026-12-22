package kettle.sample

class Statement(val text: String)

class Transaction {
    fun exec(
        stmt: String,
        args: Iterable<Pair<String, Any?>> = emptyList(),
        type: String? = null,
    ) = exec(stmt, args, type) { }

    fun <T : Any> exec(
        stmt: String,
        args: Iterable<Pair<String, Any?>> = emptyList(),
        type: String? = null,
        transform: (String) -> T?,
    ): T? = transform("$stmt/${args.count()}/${type ?: "-"}")
}
