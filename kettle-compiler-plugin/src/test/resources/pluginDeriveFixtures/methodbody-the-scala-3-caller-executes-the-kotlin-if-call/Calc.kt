package kettle.sample

class Calc {
    fun negativeLabel(n: Int): String = "negative:" + n

    fun classify(n: Int): String {
        if (n > 0) {
            return "positive"
        } else if (n == 0) {
            return "zero"
        } else {
            return negativeLabel(n)
        }
    }
}
