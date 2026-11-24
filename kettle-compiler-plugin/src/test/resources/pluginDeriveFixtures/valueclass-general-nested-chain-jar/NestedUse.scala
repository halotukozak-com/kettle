package kettle.consumer.vcgennested

import kettle.sample.{doubled, start, total, unwrap, wrap}

object NestedUse:
  def run: String =
    val w = wrap(start())
    List(
      total(w),
      total(5L),
      total(doubled(w)()),
      unwrap(w).raw,
    ).mkString("|")
