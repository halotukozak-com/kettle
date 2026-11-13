package kettle.consumer

import kettle.sample.typeName

object UseKind {
  def run: String = typeName[String]()
}
