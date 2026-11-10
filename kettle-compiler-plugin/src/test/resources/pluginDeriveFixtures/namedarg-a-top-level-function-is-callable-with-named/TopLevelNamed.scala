package kettle.consumer.named
import kettle.sample.describe

object TopLevelNamed {
  def run: String = describe(height = 3, width = 7)
}
