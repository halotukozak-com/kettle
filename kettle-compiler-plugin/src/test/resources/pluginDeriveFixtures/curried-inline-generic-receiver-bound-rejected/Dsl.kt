package kettle.sample

interface Tag {
    val label: String
}

fun <T : Tag> T.wrap(classes: String, block: T.() -> Unit): String {
    block()
    return classes + ":" + label
}
