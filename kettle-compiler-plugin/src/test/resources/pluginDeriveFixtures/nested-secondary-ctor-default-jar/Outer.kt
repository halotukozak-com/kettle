package kettle.sample

class Outer {
    data class Entry(val title: String, val description: Int? = null, val selected: Boolean = false) {
        constructor(title: String, description: String?, selected: Boolean = false) :
            this(title, description?.length, selected)
    }
}
