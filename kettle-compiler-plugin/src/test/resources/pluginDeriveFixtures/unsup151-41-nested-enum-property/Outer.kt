package kettle.sample

class Outer {
    enum class Level(val weight: Int, val label: String) {
        LOW(1, "low"),
        HIGH(5, "high"),
    }
}
