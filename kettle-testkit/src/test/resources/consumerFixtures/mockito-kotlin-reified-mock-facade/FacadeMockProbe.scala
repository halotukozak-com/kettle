package kettle.consumer.mockitokotlin

import org.mockito.kotlin.*

object FacadeMockProbe:
  def run: String =
    val list = mock[java.util.List[String]]()
    whenever(list.size()).thenReturn(7)
    val size = list.size()
    verify(list).size()
    s"size=$size"
