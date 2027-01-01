package kettle.consumer.typeref

import kettle.sample.{directTypes, typeOfType, typeRef}

object Consumer {
  def run: String = s"${typeRef[String]().getTypeName},${typeOfType[Integer]().getTypeName}|${directTypes()}"
}
