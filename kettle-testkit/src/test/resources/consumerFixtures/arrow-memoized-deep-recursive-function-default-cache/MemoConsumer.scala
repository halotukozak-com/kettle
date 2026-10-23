package kettle.consumer.arrow
import arrow.core.MemoizedDeepRecursiveFunction

object MemoConsumer {
  def run(): String = {
    val doubled = MemoizedDeepRecursiveFunction[Int, Int]((scope, n, cont) => (n * 2).asInstanceOf[Object])
    kotlin.DeepRecursiveKt.invoke(doubled, 21).toString
  }
}
