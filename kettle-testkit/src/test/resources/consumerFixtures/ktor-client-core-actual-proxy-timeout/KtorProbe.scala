package kettle.consumer.ktor
object KtorProbe:
  def run: String =
    val p: io.ktor.client.engine.ProxyConfig = io.ktor.client.engine.ProxyBuilder.socks("localhost", 1080)
    val addr = io.ktor.client.engine.resolveAddress(p)()
    val ste: io.ktor.client.network.sockets.SocketTimeoutException =
      io.ktor.client.network.sockets.SocketTimeoutException("t", null)
    val cte = new io.ktor.client.network.sockets.ConnectTimeoutException("c", null)
    s"${p.`type`()}|${addr.toString.contains("1080")}|${ste.getMessage}|${cte.getMessage}|${cte.isInstanceOf[java.net.ConnectException]}"
