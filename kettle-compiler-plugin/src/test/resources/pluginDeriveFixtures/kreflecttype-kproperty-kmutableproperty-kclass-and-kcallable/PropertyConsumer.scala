package kettle.consumer.kreflect.prop

import kettle.kreflect.prop.{Box, PropertyHandles}

object PropertyConsumer {
  def run: String = {
    val p0: kotlin.reflect.KProperty0[Int] = PropertyHandles.answerRef
    val m0: kotlin.reflect.KMutableProperty0[Int] = PropertyHandles.counterRef
    val p1: kotlin.reflect.KProperty1[Box, Int] = PropertyHandles.doubledRef
    val m1: kotlin.reflect.KMutableProperty1[Box, Int] = PropertyHandles.valueRef
    val p2: kotlin.reflect.KProperty2[Box, String, Int] = PropertyHandles.pairRef
    val m2: kotlin.reflect.KMutableProperty2[Box, String, Int] = PropertyHandles.mutablePairRef
    val k: kotlin.reflect.KClass[Box] = PropertyHandles.boxClass
    val c: kotlin.reflect.KCallable[Int] = PropertyHandles.answerCallable
    val box = new Box(4)
    m0.set(5)
    m1.set(box, 9)
    p0.getName + "|" + p0.get() + "|" + m0.get() + "|" + p1.get(box) + "|" + (p2 == null) + "|" +
      (m2 == null) + "|" + k.getSimpleName + "|" + k.isInstance(box) + "|" + c.getName
  }
}
