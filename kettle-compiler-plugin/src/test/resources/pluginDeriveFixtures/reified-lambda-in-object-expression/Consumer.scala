package kettle.consumer.lambdainobject

import kettle.sample.{instanceCheck, kotlinDirect}

object Consumer {
  def run: String = {
    val check = instanceCheck[String]()
    val fromScala = check.test("x").toString + "," + check.test(Integer.valueOf(1)) + "," + check.test(null)
    fromScala + "|" + kotlinDirect()
  }
}
