package kettle.consumer.vcnestediface
import kettle.sample.{Inner, Outer, wrapIface}

object Consumer:
  def run: String = Outer(5).toString + "|" + Inner(9).compareTo(Inner(4)) + "|" + wrapIface(Outer(5))
