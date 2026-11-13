package kettle.consumer

import kettle.sample.plainInline

object UsePlain {
  def run: String = plainInline[String]("hi") + "-" + plainInline[Int](2).toString
}
