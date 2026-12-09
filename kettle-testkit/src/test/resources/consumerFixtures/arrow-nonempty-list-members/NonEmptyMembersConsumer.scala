package arrow.core

object NonEmptyMembersConsumer {
  def run(): String = {
    val list = NonEmptyList(java.util.List.of("a", "b", "c"))
    s"${list.size}|${list.head}|${list.tail}|${list.toString}|${list.map((s: String) => s + s)}"
  }
}
