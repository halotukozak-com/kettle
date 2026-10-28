package kettle.consumer.okhttp

object OkHttpBuilderConsumer {
  def run(): String = {
    val client = new okhttp3.OkHttpClient.Builder().build()
    if client eq null then "null" else "ok"
  }
}
