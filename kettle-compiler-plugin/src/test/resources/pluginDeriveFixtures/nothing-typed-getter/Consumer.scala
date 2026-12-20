package kettle.consumer.nothinggetter

import kettle.sample.Holder

object Consumer:
  private def direct(v: Holder.Failed): String =
    try v.value
    catch case ex: IllegalStateException => "direct:" + ex.getMessage

  private def viaBase(v: Holder.Value[Int]): String =
    try "unreachable:" + v.value
    catch case ex: IllegalStateException => "base:" + ex.getMessage

  def run: String =
    val failed = new Holder[String]().failing("boom")
    val own = failed match
      case f: Holder.Failed => direct(f)
    own + "|" + viaBase(failed)
