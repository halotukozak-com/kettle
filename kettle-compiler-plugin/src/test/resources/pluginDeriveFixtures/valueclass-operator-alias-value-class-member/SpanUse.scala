package kettle.consumer.spanalias

import kettle.sample.spanOf

object SpanUse:
  def run: String =
    val symbolic = (spanOf(1) + spanOf(2, 3)).raw.size()
    val plain = spanOf(1).plus(spanOf(2, 3, 4)).raw.size()
    s"$symbolic|$plain"
