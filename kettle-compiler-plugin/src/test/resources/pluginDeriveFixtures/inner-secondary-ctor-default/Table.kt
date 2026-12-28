package kettle.sample

class Column(val name: String)

class Table(val table: String) {
    inner class PrimaryKey(val columns: Array<Column>, name: String? = null) {
        val name: String = name ?: "pk_$table"

        constructor(firstColumn: Column, vararg columns: Column, name: String? = null) :
            this(arrayOf(firstColumn) + columns.asList(), name)

        constructor(label: String, size: Int = 2) : this(arrayOf(Column(label.repeat(size))))

        fun render(): String = name + ":" + columns.joinToString("+") { it.name }
    }
}
