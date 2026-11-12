package kettle.sample

fun Int.addTo(receiver: Int, receiver_: Int): Int = this + receiver * 10 + receiver_ * 100

context(receiver: String)
fun Int.withReceiverContext(x: Int): String = receiver + this + x
