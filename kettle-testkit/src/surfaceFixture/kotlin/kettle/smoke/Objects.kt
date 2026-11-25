package kettle.smoke.objects

object Tools {
    fun label(s: String, flag: Boolean): String = if (flag) s else ""
}

class Account(val id: Int, val tags: List<String>)
