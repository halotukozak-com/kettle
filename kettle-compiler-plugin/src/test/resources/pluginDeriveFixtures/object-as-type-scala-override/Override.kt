package kettle.sample

object Loud {
    fun volume(): Int = 11
}

interface Source {
    fun pick(count: Int, r: Loud, label: String): String
}

class KotlinSource : Source {
    override fun pick(count: Int, r: Loud, label: String): String = "kt-$label-$count"
}
