package halotukozak.kettle.runtime

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

// Two conversions bridge the Unit singleton across the Scala/Kotlin boundary:
//  - kotlinUnitToScala[T]/scalaUnitToKotlin[T] (generic, union-returning) are what drives suspend.scala's
//    `R <: AnyRef` type-variable inference when it's being SOLVED from a block's return type -- their
//    declared `kotlin.Unit.type | T`/`Unit | T` return type is the view candidate scalac consults while
//    still choosing R, which is why they must stay generic (see conversions.scala's own comment: a
//    monomorphic-only version silently breaks that inference path). kotlinUnitToScala[T] alone already
//    covers a `Unit | Int`-typed call site too. A bare `Unit`-typed parameter is NOT a conversion site: scalac
//    value-discards the argument there (and warns), so the test uses a union parameter.
//  - scalaUnitValueToKotlin (monomorphic) covers a call site whose expected type is already fixed and
//    EXACTLY `kotlin.Unit.type`, not a union -- scalaUnitToKotlin[T] can't fire there (confirmed: a bare
//    `kotlin.Unit.type` target fails to unify against its declared `kotlin.Unit.type | T` return type).
class ConversionsTest:
  @Test
  def `an Int variable becomes a UInt`(): Unit =
    val count: Int = 3
    assertEquals("3", count.asUInt.toString)

  @Test
  def `a negative Int keeps Kotlin's bit pattern as a UInt`(): Unit =
    val minusOne: Int = -1
    assertEquals("4294967295", minusOne.asUInt.toString)

  @Test
  def `an Int variable becomes a ULong, UByte and UShort`(): Unit =
    val value: Int = 200
    assertEquals("200", value.asULong.toString)
    assertEquals("200", value.asUByte.toString)
    assertEquals("200", value.asUShort.toString)

  @Test
  def `a negative Int sign-extends to a ULong and truncates to a UByte`(): Unit =
    val minusOne: Int = -1
    assertEquals("18446744073709551615", minusOne.asULong.toString)
    assertEquals("255", minusOne.asUByte.toString)
    assertEquals("65535", minusOne.asUShort.toString)

  @Test
  def `a Long variable becomes every unsigned type`(): Unit =
    val value: Long = 5000000000L
    assertEquals("5000000000", value.asULong.toString)
    assertEquals("705032704", value.asUInt.toString)
    assertEquals("0", 256L.asUByte.toString)
    assertEquals("1", 65537L.asUShort.toString)

  @Test
  def `kotlinUnitToScala turns the real kotlin Unit singleton into Scala's unit`(): Unit =
    val converted: Unit | Int = kotlinUnitToScala[Int](kotlin.Unit)
    assertEquals((), converted)

  @Test
  def `kotlinUnitToScala leaves a non-Unit value of the other arm untouched`(): Unit =
    val converted: Unit | Int = kotlinUnitToScala[Int](42)
    assertEquals(42, converted)

  @Test
  def `scalaUnitToKotlin turns Scala's unit into the real kotlin Unit singleton`(): Unit =
    val converted: kotlin.Unit.type | Int = scalaUnitToKotlin[Int](())
    assertSame(kotlin.Unit, converted)

  @Test
  def `scalaUnitToKotlin leaves a non-Unit value of the other arm untouched`(): Unit =
    val converted: kotlin.Unit.type | Int = scalaUnitToKotlin[Int](7)
    assertEquals(7, converted)

  @Test
  def `round-trips the kotlin Unit singleton through both generic conversions`(): Unit =
    val toScala: Unit | Int = kotlinUnitToScala[Int](kotlin.Unit)
    val backToKotlin: kotlin.Unit.type | Int = scalaUnitToKotlin[Int](toScala)
    assertSame(kotlin.Unit, backToKotlin)

  @Test
  def `scalaUnitValueToKotlin turns Scala's unit into the real kotlin Unit singleton`(): Unit =
    val converted: kotlin.Unit.type = scalaUnitValueToKotlin(())
    assertSame(kotlin.Unit, converted)

  // The two tests below call neither conversion by name -- they rely entirely on the compiler inserting
  // `kotlinUnitToScala`/`scalaUnitToKotlin` at the call site because the argument's type doesn't match the
  // parameter type. If the `implicit` modifier were ever dropped, or `scala.language.implicitConversions`
  // stopped being in scope, these two would fail to COMPILE, not just fail an assertion.

  private def requiresScalaUnit(u: Unit | Int): Unit | Int = u

  private def requiresKotlinUnit(u: kotlin.Unit.type): kotlin.Unit.type = u

  @Test
  def `a kotlin Unit value is implicitly adapted at a Scala Unit-typed call site`(): Unit =
    val kotlinUnitValue: kotlin.Unit.type = kotlin.Unit
    assertEquals((), requiresScalaUnit(kotlinUnitValue))

  @Test
  def `a Scala unit value is implicitly adapted at a bare kotlin Unit-typed call site`(): Unit =
    val scalaUnitValue: Unit = ()
    assertSame(kotlin.Unit, requiresKotlinUnit(scalaUnitValue))

  // The real production shape (suspend.scala's `R <: AnyRef` solved from `R | CoroutineSuspended`): the
  // expected type is a UNION containing kotlin.Unit.type, not kotlin.Unit.type alone. Subtyping alone
  // places the converted singleton into the union once the monomorphic conversion has fired.
  private def requiresKotlinUnitOrInt(u: kotlin.Unit.type | Int): kotlin.Unit.type | Int = u

  @Test
  def `a Scala unit value is implicitly adapted at a kotlin-Unit-or-T union call site`(): Unit =
    val scalaUnitValue: Unit = ()
    assertSame(kotlin.Unit, requiresKotlinUnitOrInt(scalaUnitValue))

  @Test
  def `a Unit-returning Scala function converts through the plain conversion`(): Unit =
    var seen = 0
    val callback: Int => Unit = i => seen = i
    val zero: kotlin.jvm.functions.Function0[Unit] = () => seen = -1
    val one: kotlin.jvm.functions.Function1[Int, Unit] = callback
    val two: kotlin.jvm.functions.Function2[Int, Int, Unit] = (a: Int, b: Int) => seen = a + b
    one.invoke(4)
    assertEquals(4, seen)
    two.invoke(2, 3)
    assertEquals(5, seen)
    zero.invoke()
    assertEquals(-1, seen)

  @Test
  def `a value-yielding Scala function converts to a Unit-returning Kotlin function`(): Unit =
    val out = new StringBuilder
    val zero: kotlin.jvm.functions.Function0[Unit] = () => out.append('z')
    val one: kotlin.jvm.functions.Function1[Int, Unit] = (i: Int) => out.append(i)
    val two: kotlin.jvm.functions.Function2[Int, Int, Unit] = (a: Int, b: Int) => out.append(a + b)
    zero.invoke()
    one.invoke(1)
    two.invoke(2, 3)
    assertEquals("z15", out.toString)

  @Test
  def `a Scala function keeps its result for a Kotlin function that returns a value`(): Unit =
    val one: kotlin.jvm.functions.Function1[Int, String] = (i: Int) => i.toString
    assertEquals("7", one.invoke(7))
