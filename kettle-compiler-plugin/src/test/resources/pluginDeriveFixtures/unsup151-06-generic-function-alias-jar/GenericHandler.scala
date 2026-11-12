package kettle.consumer.aliases

import kettle.sample.{Handler, dispatch}

object GenericHandler {
  def run: String = {
    val log = new StringBuilder
    val handler: Handler[String] = s => { log.append(s); () }
    dispatch(handler, "n=3")
    log.toString
  }
}
