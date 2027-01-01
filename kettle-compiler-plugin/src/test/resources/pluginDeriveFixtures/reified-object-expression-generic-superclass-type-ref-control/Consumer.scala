package kettle.consumer.typeref

import kettle.sample.{directTypes, typeRef}

object Consumer {
  def run: String = s"${typeRef[String]().getTypeName}|${directTypes()}"
}
