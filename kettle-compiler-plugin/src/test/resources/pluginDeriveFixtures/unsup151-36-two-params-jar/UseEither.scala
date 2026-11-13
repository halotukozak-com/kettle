package kettle.consumer

import kettle.sample.either

object UseEither {
  def run: String = {
    def check(x: AnyRef): String = either[String, Integer](7L, x, classOf[String], classOf[Integer]).toString
    check("s") + "-" + check(Integer.valueOf(5)) + "-" + check(java.lang.Double.valueOf(2.0))
  }
}
