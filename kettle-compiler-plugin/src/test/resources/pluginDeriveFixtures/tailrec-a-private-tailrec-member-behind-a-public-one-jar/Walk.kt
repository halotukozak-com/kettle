package kettle.tailrec3

class Walk {
    fun depth(n: Int): Int = go(n, 0)

    private tailrec fun go(n: Int, acc: Int): Int = if (n == 0) acc else go(n - 1, acc + 1)
}
