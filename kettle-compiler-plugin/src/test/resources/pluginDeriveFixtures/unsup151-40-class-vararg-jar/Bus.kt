package kettle.sample

class Bus(val name: String) {
    fun post(vararg tags: String): String = name + ":" + tags.joinToString(",")

    fun postAt(vararg tags: String, level: Int): String = name + "@" + level + ":" + tags.joinToString(",")

    fun postAll(tags: List<String>): String = name + "#" + tags.joinToString(",")

    fun count(vararg ids: Int): Int = ids.sum()

    fun hasMethod(): Boolean = true
}
