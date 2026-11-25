package kettle.consumer.reifiedctx

import kettle.sample.{Sink, expectedList, recordClass, recordType}

object Consumer {
  def run: String = {
    val sink = new Sink()
    given Sink = sink
    val isString = recordClass[String]("x")
    val notString = recordClass[String](Integer.valueOf(1))
    val sameType = recordType[java.util.List[String]](new java.util.ArrayList[String]()) == expectedList()
    s"$isString|$notString|$sameType|${sink.seen}"
  }
}
