package kettle.sample

data class Point(val x: Int, val y: Int)

data class Wrapper<T>(val value: T, val label: String)
