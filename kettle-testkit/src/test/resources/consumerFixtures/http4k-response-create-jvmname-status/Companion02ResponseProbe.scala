package kettle.consumer.http4k

object Companion02ResponseProbe {
  def viaInvokeSugar(): Int =
    org.http4k.core.Response(org.http4k.core.Status.OK, "HTTP/1.1").status.code
  def viaRealJvmName(): Int =
    org.http4k.core.Response.create(org.http4k.core.Status.CREATED, "HTTP/1.1").status.code
}
