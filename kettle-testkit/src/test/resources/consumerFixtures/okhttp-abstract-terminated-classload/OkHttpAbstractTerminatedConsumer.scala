package kettle.consumer.okhttp

object OkHttpAbstractTerminatedConsumer {
  def run(): String =
    classOf[okhttp3.WebSocketListener].getName + "|" +
      classOf[okhttp3.internal.concurrent.Task].getName + "|" +
      // MemoryCache is generic (`abstract class MemoryCache<K, V>`); classOf needs wildcard type
      // arguments. `.getName` still returns the erased binary name.
      classOf[okhttp3.internal.dns.MemoryCache[?, ?]].getName
}
