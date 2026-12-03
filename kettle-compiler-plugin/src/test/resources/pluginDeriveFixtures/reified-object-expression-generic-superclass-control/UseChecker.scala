package kettle.consumer

import kettle.sample.checker

object UseChecker {
  def run: String = checker[String]().test("a").toString
}
