package kettle.consumer.serialplugin
import kettle.serialplugin.*

object Consumer:
  def run: String =
    val wrapper = Wrapper(Cookie("session", "abc"), "t")
    encodeWrapper(wrapper)
