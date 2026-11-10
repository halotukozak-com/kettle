package kettle.consumer.unsignedshape1

object Consumer {
  // Sign-bit/high-bit boundary values: an operand read as unsigned differs from its
  // signed reading here (e.g. Int.MinValue == 2147483648u unsigned).
  def uintLessBoundary: Boolean = kettle.sample.uintLess(Int.MinValue, 1)
  def uintCompareBoundary: Int = kettle.sample.uintCompare(Int.MinValue, 1)
  def uintDivBoundary: Int = kettle.sample.uintDiv(Int.MinValue, 2)
  def uintRemBoundary: Int = kettle.sample.uintRem(-2147483647, 10)
  def uintPlusRegression: Int = kettle.sample.uintPlus(Int.MaxValue, 1)
  def uintMinusRegression: Int = kettle.sample.uintMinus(0, 1)
  def ulongLessBoundary: Boolean = kettle.sample.ulongLess(Long.MinValue, 1L)
  def ulongCompareBoundary: Int = kettle.sample.ulongCompare(Long.MinValue, 1L)
  def ulongDivBoundary: Long = kettle.sample.ulongDiv(Long.MinValue, 2L)
  def ubyteLessBoundary: Boolean = kettle.sample.ubyteLess((-128).toByte, 1.toByte)
  def ushortLessBoundary: Boolean = kettle.sample.ushortLess((-32768).toShort, 1.toShort)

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
