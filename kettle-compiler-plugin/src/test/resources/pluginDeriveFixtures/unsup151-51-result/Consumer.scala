package kettle.consumer.n51result

import kettle.sample.{`try it`, `make result`}

object Consumer {
  def run: String = `try it`(`make result`(4)).toString
}
