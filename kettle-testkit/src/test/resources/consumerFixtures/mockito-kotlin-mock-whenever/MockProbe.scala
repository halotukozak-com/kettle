package kettle.consumer.mockitokotlin

import org.mockito.Mockito
import org.mockito.kotlin.{MockitoKt, OngoingStubbingKt}

object MockProbe:
  def run: String =
    val list = Mockito.mock(classOf[java.util.List[String]])
    OngoingStubbingKt.whenever(list.size()).thenReturn(7)
    MockitoKt.validateMockitoUsage()
    s"size=${list.size()}"
