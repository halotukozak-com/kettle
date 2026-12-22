package kettle.anyvaldata

@JvmInline
value class Id(val raw: Int)

data class Tagged(val id: Id, val label: String = "none")
