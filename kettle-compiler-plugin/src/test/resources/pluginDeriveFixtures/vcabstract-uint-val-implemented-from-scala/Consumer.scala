package kettle.consumer.uintval

import kettle.sample.*

final class ScalaSized extends Sized:
  val size: Int = 41

final class ScalaBase extends SizedBase:
  val limit: Int = 7

object Consumer:
  def run: String = List(readSize(new ScalaSized), new ScalaBase().describe()).mkString("|")
