package kettle.consumer.vc62duration
import kettle.sample.{longerDuration, shorterDuration}

object Consumer:
  def run: Boolean = longerDuration().compareTo(shorterDuration()) > 0
