package kettle.consumer

import kettle.sample.{kotlinDirect, onlyOf}

object UseOnly {
  def run: String =
    onlyOf[String](java.util.List.of[Object]("a", Integer.valueOf(1), "b")).toString + "|" + kotlinDirect()
}
