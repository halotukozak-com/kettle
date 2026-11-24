package kettle.tailrec2

class Counter(val limit: Int)

tailrec fun Counter.triangle(i: Int = 0, acc: Long = 0): Long = if (i > limit) acc else triangle(i + 1, acc + i)
