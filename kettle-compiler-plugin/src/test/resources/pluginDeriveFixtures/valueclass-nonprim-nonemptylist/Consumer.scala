package kettle.consumer.vc17names
import kettle.sample.namesFirst
import java.util.Arrays

object Consumer:
  def run: String = namesFirst(Arrays.asList("first", "second"))
