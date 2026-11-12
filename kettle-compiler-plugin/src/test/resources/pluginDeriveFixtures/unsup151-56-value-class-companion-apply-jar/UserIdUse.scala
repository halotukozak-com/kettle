package kettle.consumer.vcapply

import kettle.sample.UserId

object UserIdUse {
  def run: String =
    List(UserId.apply(5), UserId("x").raw).mkString("|")
}
