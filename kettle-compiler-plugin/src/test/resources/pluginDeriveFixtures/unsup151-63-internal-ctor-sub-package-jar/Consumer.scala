package kettle.sample.sub

import kettle.sample.{Count, UserId}

object Consumer {
  def run: String = {
    val id = UserId("u2")
    List(id.v, Count(4).n + 1).mkString("|")
  }
}
