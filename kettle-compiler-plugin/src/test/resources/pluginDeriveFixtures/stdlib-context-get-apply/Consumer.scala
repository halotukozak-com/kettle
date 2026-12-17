package kettle.consumer.contexts

import kettle.sample.*

object Consumer:
  def run: String =
    scala.List(tag().apply(Tag.Key), empty().apply(Tag.Key)).mkString(" ")
