package kettle.consumer.http4k

object Companion01StatusProbe {
  def okCode(): Int = org.http4k.core.Status.OK.code
  def createdCode(): Int = org.http4k.core.Status.CREATED.code
  def okDescription(): String = org.http4k.core.Status.OK.description
}
