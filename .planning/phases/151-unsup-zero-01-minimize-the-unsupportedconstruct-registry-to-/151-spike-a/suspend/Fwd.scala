package q
import kotlin.coroutines.{Continuation, CoroutineContext, EmptyCoroutineContext}
import java.util.concurrent.CountDownLatch
import kotlin.coroutines.intrinsics.CoroutineSingletons

object Run:
  def run(body: Continuation[Object] => Object): Object =
    val latch = new CountDownLatch(1)
    var res: Object = null
    val k = new Continuation[Object]:
      def getContext: CoroutineContext = EmptyCoroutineContext.INSTANCE
      def resumeWith(r: Object): Unit = { res = r; latch.countDown() }
    val v = body(k)
    if v eq CoroutineSingletons.COROUTINE_SUSPENDED then { latch.await(); res } else v

object Main:
  def main(args: Array[String]): Unit =
    val m = new p.M
    def r(b: Continuation[Object] => Object): Unit = println(Run.run(b))
    r(BytecodeFwd.f("x", _)); r(BytecodeFwd.slow("x", _)); r(BytecodeFwd.f2("x", 9, _))
    r(BytecodeFwd.mid("B", _)); r(BytecodeFwd.mid2(5, "B", _))
    r(BytecodeFwd.g("u", _)); r(BytecodeFwd.h("u", _)); r(BytecodeFwd.h2("u", 7, _))
    r(BytecodeFwd.mf(m, "x", _)); r(BytecodeFwd.mmid(m, "B", _)); r(BytecodeFwd.mmid2(m, 5, "B", _))
    r(BytecodeFwd.mg(m, "u", _)); r(BytecodeFwd.mh(m, "u", _)); r(BytecodeFwd.mh2(m, "u", 7, _))
