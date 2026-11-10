package kettle.consumer.appliedparent
import kettle.plugin.appliedparent.StringBox

object StringBoxConsumer {
  def run: String = new StringBox("hi").get()
}
