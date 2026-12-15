package halotukozak.kettle.runtime

import scala.language.implicitConversions

implicit def kotlinUnitToScala[T](unit: kotlin.Unit.type | T): Unit | T = (unit: Any) match
  case _: kotlin.Unit.type => ()
  case other => other.asInstanceOf[T]

implicit def scalaUnitToKotlin[T](unit: Unit | T): kotlin.Unit.type | T =
  if unit == () then kotlin.Unit else unit.asInstanceOf[T]

implicit def scalaUnitValueToKotlin(unit: Unit): kotlin.Unit.type = kotlin.Unit

implicit def intToUInt(value: Int): kotlin.UInt = kotlin.text.toUInt(Integer.toUnsignedString(value))()

implicit def longToULong(value: Long): kotlin.ULong = kotlin.text.toULong(java.lang.Long.toUnsignedString(value))()

implicit def intToULong(value: Int): kotlin.ULong = longToULong(value.toLong)
