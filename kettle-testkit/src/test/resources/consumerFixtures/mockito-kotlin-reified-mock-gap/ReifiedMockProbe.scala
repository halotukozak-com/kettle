package kettle.consumer.mockitokotlin

import org.mockito.kotlin.MockingKt

object ReifiedMockProbe:
  def run: String = MockingKt.mock[java.util.List[String]]("list").toString
