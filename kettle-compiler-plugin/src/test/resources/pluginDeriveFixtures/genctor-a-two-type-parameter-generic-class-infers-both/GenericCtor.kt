package kettle.sample

class Box<out T>(val value: T)

class Circle(val radius: Double)

class Pair<A, B>(val a: A, val b: B)

class Tag(val name: String)
