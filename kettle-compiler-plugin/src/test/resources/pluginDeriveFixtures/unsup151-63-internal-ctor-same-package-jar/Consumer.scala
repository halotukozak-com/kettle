package kettle.sample

object Consumer {
  def run: String = {
    val id = UserId("u1")
    List(id.v, Count(3).n + 1, describe(id)).mkString("|")
  }
}
