package p
import kotlin.coroutines.*

@JvmInline value class UserId(val v: String)

suspend fun f(a: String, b: Int = 3): String = "f:$a:$b"
suspend fun mid(a: Int = 1, b: String, c: Int = 2): String = "mid:$a:$b:$c"
suspend fun slow(a: String, b: Int = 3): String = suspendCoroutine { c -> Thread { Thread.sleep(50); c.resume("slow:$a:$b") }.start() }
suspend fun g(id: UserId): String = "g:${id.v}"
suspend fun h(id: UserId, n: Int = 1): String = "h:${id.v}:$n"

class M {
    suspend fun f(a: String, b: Int = 3): String = "mf:$a:$b"
    suspend fun mid(a: Int = 1, b: String, c: Int = 2): String = "mmid:$a:$b:$c"
    suspend fun g(id: UserId): String = "mg:${id.v}"
    suspend fun h(id: UserId, n: Int = 1): String = "mh:${id.v}:$n"
}

fun <T> runS(block: suspend () -> T): T {
    var r: Result<T>? = null
    val latch = java.util.concurrent.CountDownLatch(1)
    block.startCoroutine(Continuation(EmptyCoroutineContext) { r = it; latch.countDown() })
    latch.await()
    return r!!.getOrThrow()
}
object KDirect {
    @JvmStatic fun main(args: Array<String>) {
        val m = M()
        println(runS { f("x") }); println(runS { slow("x") }); println(runS { f("x", 9) })
        println(runS { mid(b = "B") }); println(runS { mid(5, "B") })
        println(runS { g(UserId("u")) }); println(runS { h(UserId("u")) }); println(runS { h(UserId("u"), 7) })
        println(runS { m.f("x") }); println(runS { m.mid(b = "B") }); println(runS { m.mid(5,"B") })
        println(runS { m.g(UserId("u")) }); println(runS { m.h(UserId("u")) }); println(runS { m.h(UserId("u"), 7) })
    }
}
