package halotukozak.kettle.runtime.reflect

import halotukozak.kettle.runtime.reflect.fixture.*
import kotlin.reflect.KType
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import scala.compiletime.testing.typeChecks

object ErasureProbe:
  def takesEvidence[T](using KTypeOf[T]): Int = 0
  def wantsGivenKType(using k: KType): KType = k
  def takesKType(k: KType): KType = k

class KTypeOfErasureTest:
  @Test
  def `a KTypeOf is accepted where a KType is expected`(): Unit =
    val evidence = summon[KTypeOf[User]]
    assertEquals(KTypeFixtureKt.expectedUser(), ErasureProbe.takesKType(evidence))

  @Test
  def `a plain KType is not accepted as a KTypeOf`(): Unit =
    val kType: KType = KTypeFixtureKt.expectedUser()
    assertFalse(typeChecks("val e: KTypeOf[User] = kType"))
    assertFalse(typeChecks("ErasureProbe.takesEvidence[User](using kType)"))

  @Test
  def `a using KTypeOf parameter erases to KType`(): Unit =
    val method = ErasureProbe.getClass.getDeclaredMethods.find(_.getName == "takesEvidence").get
    assertEquals(List(classOf[KType]), method.getParameterTypes.toList)

  @Test
  def `a user given KType and the KTypeOf given are not ambiguous for KTypeOf`(): Unit =
    given userKType: KType = KTypeFixtureKt.expectedInt()
    assertEquals(KTypeFixtureKt.expectedUser(), summon[KTypeOf[User]])

  @Test
  def `the KTypeOf given is not picked up for a plain using KType parameter`(): Unit =
    assertFalse(typeChecks("ErasureProbe.wantsGivenKType"))

  @Test
  def `a user given KType is the one used for a plain using KType parameter`(): Unit =
    given userKType: KType = KTypeFixtureKt.expectedInt()
    assertEquals(KTypeFixtureKt.expectedInt(), ErasureProbe.wantsGivenKType)

  @Test
  def `javap shows the erased descriptor of a using KTypeOf parameter`(): Unit =
    val classes = java.nio.file.Paths.get(ErasureProbe.getClass.getProtectionDomain.getCodeSource.getLocation.toURI)
    val javap = java.nio.file.Paths.get(System.getProperty("java.home"), "bin", "javap")
    val process = new ProcessBuilder(javap.toString, "-p", "-s", "-cp", classes.toString, ErasureProbe.getClass.getName)
      .redirectErrorStream(true)
      .start()
    val output = new String(process.getInputStream.readAllBytes())
    assertEquals(0, process.waitFor(), output)
    assertTrue(output.contains("descriptor: (Lkotlin/reflect/KType;)I"), output)
