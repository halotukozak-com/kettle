package kettle.consumer.unsignedshape1

import kettle.sample.{ubyteLess, uintCompare, uintDiv, uintLess, uintMinus, uintPlus, uintRem, ulongCompare, ulongDiv, ulongLess, ushortLess}
import kotlin.text.{toUByte, toUInt, toULong, toUShort}

object Consumer {
  // Sign-bit/high-bit boundary values, built from their unsigned decimal text: an operand read as
  // unsigned differs from its signed reading here (e.g. 2147483648u is Int.MinValue signed).
  private def uint(text: String) = toUInt(text)()
  private def ulong(text: String) = toULong(text)()

  def uintLessBoundary: Boolean = uintLess(uint("2147483648"), uint("1"))
  def uintCompareBoundary: Int = uintCompare(uint("2147483648"), uint("1"))
  def uintDivBoundary: Int = uintDiv(uint("2147483648"), uint("2")).toString.toLong.toInt
  def uintRemBoundary: Int = uintRem(uint("2147483649"), uint("10")).toString.toLong.toInt
  def uintPlusRegression: Int = uintPlus(uint("2147483647"), uint("1")).toString.toLong.toInt
  def uintMinusRegression: Int = uintMinus(uint("0"), uint("1")).toString.toLong.toInt
  def ulongLessBoundary: Boolean = ulongLess(ulong("9223372036854775808"), ulong("1"))
  def ulongCompareBoundary: Int = ulongCompare(ulong("9223372036854775808"), ulong("1"))
  def ulongDivBoundary: Long = ulongDiv(ulong("9223372036854775808"), ulong("2")).toString.toLong
  def ubyteLessBoundary: Boolean = ubyteLess(toUByte("128")(), toUByte("1")())
  def ushortLessBoundary: Boolean = ushortLess(toUShort("32768")(), toUShort("1")())

  def run: String = List(
    uintLessBoundary,
    uintCompareBoundary,
    uintDivBoundary,
    uintRemBoundary,
    uintPlusRegression,
    uintMinusRegression,
    ulongLessBoundary,
    ulongCompareBoundary,
    ulongDivBoundary,
    ubyteLessBoundary,
    ushortLessBoundary
  ).mkString(",")
}
