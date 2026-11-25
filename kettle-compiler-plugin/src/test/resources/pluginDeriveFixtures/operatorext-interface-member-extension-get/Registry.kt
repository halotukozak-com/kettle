package kettle.sample

class Box(val items: List<String>)

interface Registry {
    operator fun Box.get(i: Int): String = items[i] + "@" + i
}

class DefaultRegistry : Registry
