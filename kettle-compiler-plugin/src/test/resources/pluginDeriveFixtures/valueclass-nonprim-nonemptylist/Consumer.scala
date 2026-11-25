package kettle.consumer.vc17names
import kettle.sample.{Names, namesFirst}
import java.util.Arrays

object Consumer:
  def run: String = namesFirst(Names(Arrays.asList("first", "second")))
