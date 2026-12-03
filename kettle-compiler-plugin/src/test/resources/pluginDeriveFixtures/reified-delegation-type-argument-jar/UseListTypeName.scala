package kettle.consumer

import kettle.sample.{kotlinDirect, listTypeName}

object UseListTypeName {
  def run: String = listTypeName[String]() + "|" + kotlinDirect()
}
