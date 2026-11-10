package kettle.sample
import kotlin.coroutines.Continuation
fun edge(c: Continuation<Int>): String = "plain-edge"
suspend fun edge(): Int = 7
