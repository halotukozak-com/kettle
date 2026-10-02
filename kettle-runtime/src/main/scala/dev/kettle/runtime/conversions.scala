package dev.kettle.runtime

import kotlin.coroutines.Continuation

import scala.language.implicitConversions

implicit def kotlinUnitToScala[T](unit: kotlin.Unit.type | T): Unit | T = (unit: @unchecked) match
  case kotlin.Unit() => ()
  case other: T @unchecked => other
implicit def scalaUnitToKotlin[T](unit: Unit | T): kotlin.Unit.type | T =
  if unit == () then kotlin.Unit else unit.asInstanceOf[T]

implicit def scalaUnitValueToKotlin(unit: Unit): kotlin.Unit.type = kotlin.Unit
