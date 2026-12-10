package kettle.sample

class Adder(val base: UInt) {
  fun sum(vararg xs: UInt): UInt = xs.fold(base) { acc, x -> acc + x }
}
