package kettle.sample

@JvmInline
value class Id(val value: Int)

fun wrap(x: Id, d: Int = 10, block: (Int) -> Int): Id = Id(block(x.value) + d)

fun label(prefix: String, block: (String) -> Id): Id = block(prefix)

fun maybe(x: Id?, tag: String, block: (String) -> String): String = tag + (x?.value ?: -1) + block(tag)

fun Id.plusBlock(extra: Int, block: (Int) -> Int): Id = Id(value + extra + block(value))

object Tools {
    fun twice(x: Id, tag: String, block: (Id) -> Id): Id = block(block(x))
}
