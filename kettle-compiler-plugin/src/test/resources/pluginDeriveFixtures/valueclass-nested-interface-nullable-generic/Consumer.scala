package kettle.consumer.vcnestedifaceboxed
import kettle.sample.{Outer, countOuters, describe, outerOrNull}

object Consumer:
  def run: String = describe(outerOrNull(5)) + "|" + describe(Outer(6)) + "|" + countOuters(java.util.Arrays.asList(Outer(1), Outer(2)))
