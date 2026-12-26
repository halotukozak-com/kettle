package kettle.consumer.suspendmember

import kettle.sample.{instanceMatcher, matches, kotlinDirect}

object Consumer {
  def run: String = {
    val matcher = instanceMatcher[String]()
    val fromScala = matcher.eventClass.getSimpleName + "," + matches(matcher, "x") + "," + matches(matcher, Integer.valueOf(1))
    fromScala + "|" + kotlinDirect()
  }
}
