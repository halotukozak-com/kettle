// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. A mock is stubbed through the Kotlin helpers, called, and inspected.
import org.mockito.Mockito
import org.mockito.kotlin.*

@main def use(): Unit =
  val list = Mockito.mock(classOf[java.util.List[String]])
  val _ = whenever(list.size()).doReturn(3)
  assert(list.size() == 3)
  assert(mockingDetails(list).isMock)
  reset(list)
  assert(list.size() == 0)
  println("mockito-kotlin: ok")
