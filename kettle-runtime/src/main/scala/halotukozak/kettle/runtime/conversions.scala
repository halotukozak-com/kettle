package halotukozak.kettle.runtime

import scala.language.implicitConversions

implicit def kotlinUnitToScala[T](unit: kotlin.Unit.type | T): Unit | T = (unit: Any) match
  case _: kotlin.Unit.type => ()
  case other => other.asInstanceOf[T]

implicit def scalaUnitToKotlin[T](unit: Unit | T): kotlin.Unit.type | T =
  if unit == () then kotlin.Unit else unit.asInstanceOf[T]

implicit def scalaUnitValueToKotlin(unit: Unit): kotlin.Unit.type = kotlin.Unit

implicit def intToUInt(value: Int): kotlin.UInt = kotlin.toUInt(value)()

implicit def longToULong(value: Long): kotlin.ULong = kotlin.toULong(value)()

implicit def intToULong(value: Int): kotlin.ULong = kotlin.toULong(value)()
