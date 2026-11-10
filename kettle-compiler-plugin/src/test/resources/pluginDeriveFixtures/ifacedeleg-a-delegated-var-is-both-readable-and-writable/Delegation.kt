package kettle.sample

interface Repo {
    fun find(id: Int): String
    val count: Int
    var cursor: Int
}

class Backing : Repo {
    override fun find(id: Int): String = "row" + id
    override val count: Int = 3
    override var cursor: Int = 0
}

class Store(b: Backing) : Repo by b
