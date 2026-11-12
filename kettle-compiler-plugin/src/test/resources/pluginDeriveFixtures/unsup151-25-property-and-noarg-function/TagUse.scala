package kettle.consumer.tag

object TagUse:
  def run: String =
    List(kettle.sample.tag, kettle.sample.tag()).mkString("|")
