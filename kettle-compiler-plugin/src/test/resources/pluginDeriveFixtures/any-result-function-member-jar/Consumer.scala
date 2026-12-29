package kettle.consumer.anyresultmember

import halotukozak.kettle.runtime.*
import kettle.sample.*

class ScalaHandler extends Handler {
  override val transform: kotlin.jvm.functions.Function1[Int, Any] = (i: Int) => i + 1000
  override def make(): kotlin.jvm.functions.Function0[Any] = () => "scala"
}

object Consumer {
  def run: String = {
    val out = new StringBuilder
    out.append(new DoubleHandler().run(4)).append(' ')
    out.append(new ScalaHandler().run(4)).append(' ')
    out.append(provider().invoke()).append(' ')
    out.append(provider()()).append(' ')
    out.append(numberProvider().invoke()).append(' ')
    out.append(numberProvider()()).append(' ')
    val boxed: Any = numberProvider()()
    out.append(boxed == 99)
    out.toString
  }
}
