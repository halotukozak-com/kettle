package kettle.sample

data class Item(val id: Int) {
    companion object {
        fun of(vararg ids: Int): List<Item> = ids.map { Item(it) }

        fun tag(vararg s: String): String = s.joinToString("|")

        fun single(id: Int): Item = Item(id)
    }
}
