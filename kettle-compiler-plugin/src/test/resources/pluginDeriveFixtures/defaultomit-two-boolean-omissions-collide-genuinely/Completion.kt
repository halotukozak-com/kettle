package kettle.sample

fun invokeOnCompletion(
    onCancelling: Boolean = false,
    invokeImmediately: Boolean = true,
    handler: (String) -> Unit,
): String {
    handler("$onCancelling:$invokeImmediately")
    return "done"
}
