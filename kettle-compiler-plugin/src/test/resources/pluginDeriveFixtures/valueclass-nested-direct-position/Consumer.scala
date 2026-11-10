package kettle.consumer.vc62nested

object Consumer:
  def runTwoLevel: Int = kettle.sample.unwrap(kettle.sample.wrap(5))
  def runThreeLevel: Int = kettle.sample.unwrap2(kettle.sample.wrap2(5))
  def run: String = runTwoLevel.toString + "|" + runThreeLevel.toString
