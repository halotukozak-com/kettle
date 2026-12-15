package halotukozak.kettle.runtime

import scala.language.implicitConversions

implicit def kotlinUnitToScala[T](unit: kotlin.Unit.type | T): Unit | T = (unit: Any) match
  case _: kotlin.Unit.type => ()
  case other => other.asInstanceOf[T]

implicit def scalaUnitToKotlin[T](unit: Unit | T): kotlin.Unit.type | T =
  if unit == () then kotlin.Unit else unit.asInstanceOf[T]

implicit def scalaUnitValueToKotlin(unit: Unit): kotlin.Unit.type = kotlin.Unit

// Int and Long literals to UInt and ULong, checked while compiling. Like Kotlin, only a non-negative literal
// converts; a variable, any other expression or a negative literal is a compile error.
inline implicit def intToUInt(inline value: Int): kotlin.UInt = ${ UnsignedConversionMacros.uintFromInt('value) }

inline implicit def intToULong(inline value: Int): kotlin.ULong = ${ UnsignedConversionMacros.ulongFromInt('value) }

inline implicit def longToULong(inline value: Long): kotlin.ULong = ${ UnsignedConversionMacros.ulongFromLong('value) }
