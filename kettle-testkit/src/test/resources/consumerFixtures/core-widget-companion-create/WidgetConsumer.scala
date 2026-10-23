package kettle.consumer
import kettle.core.Widget
object WidgetConsumer {
  def run(): Int = Widget.create(5).id
}
