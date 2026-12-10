package kettle.sample

fun build(
    receiver: String? = null,
    params: List<Int> = emptyList(),
    ret: String,
    context: List<String> = emptyList(),
): String = "four:$receiver:${params.size}:$ret:${context.size}"

fun build(
    receiver: String? = null,
    params: List<Int> = emptyList(),
    ret: String,
): String = "three:$receiver:${params.size}:$ret"
