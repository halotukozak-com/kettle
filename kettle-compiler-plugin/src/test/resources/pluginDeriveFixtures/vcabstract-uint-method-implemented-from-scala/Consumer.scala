package kettle.consumer.uintmethod

import halotukozak.kettle.runtime.*
import kettle.sample.*
import kotlin.UInt

final class ScalaScaler extends Scaler:
  def scale(x: UInt): UInt = plusTen(x)

final class ScalaTwice extends ScalerBase:
  def twice(x: UInt): UInt = plusTen(plusTen(x))

object Consumer:
  def run: String =
    val scala = new ScalaScaler
    val kotlin = kotlinScaler()
    List(
      scala.scale(1).toString,
      callScaler(scala, 2).toString,
      kotlin.scale(4).toString,
      callScaler(kotlin, 5).toString,
      callTwice(new ScalaTwice, 6).toString,
    ).mkString("|")
