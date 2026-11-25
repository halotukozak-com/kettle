package kettle.consumer

import kettle.sample.listTypeName

object UseListTypeName {
  def run: String = listTypeName[String]
}
