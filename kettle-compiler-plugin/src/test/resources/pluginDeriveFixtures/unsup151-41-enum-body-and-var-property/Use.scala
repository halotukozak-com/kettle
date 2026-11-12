package kettle.consumer

import kettle.sample.Op

object Use {
  def run: String = {
    Op.PLUS.tag = "q"
    Op.PLUS.doubled.toString + Op.TIMES.doubled.toString + Op.PLUS.tag + Op.TIMES.tag + "|" +
      Op.PLUS.apply(10).toString + Op.TIMES.apply(10).toString
  }
}
