package kettle.consumer

import kettle.sample.{Config, WebSockets}

object Use {
  def run: String =
    val config = Config()
    config.WebSockets(() => "installed")
    config.seen + "," + WebSockets.Plugin.key + "," + (WebSockets.make() != null)
}
