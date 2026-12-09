package arrow.core

object NonEmptyFactoryConsumer {
  def run(): String = {
    val list = NonEmptyList(java.util.List.of(1, 2, 3))
    val set = NonEmptySet(java.util.Set.of(5, 6))
    s"${list.head}|${list.toList()}|${set.isEmpty()}"
  }
}
