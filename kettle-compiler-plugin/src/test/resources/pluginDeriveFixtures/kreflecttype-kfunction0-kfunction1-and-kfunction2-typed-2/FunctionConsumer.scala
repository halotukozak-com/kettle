package kettle.consumer.kreflect.fn

import kettle.kreflect.fn.FunctionHandles

object FunctionConsumer {
  def run: String = {
    val f0: kotlin.reflect.KFunction[Int] = FunctionHandles.fortyTwoRef
    val f1: kotlin.reflect.KFunction[Int] = FunctionHandles.squareRef
    val f2: kotlin.reflect.KFunction[Int] = FunctionHandles.addRef
    val r0 = f0.asInstanceOf[kotlin.jvm.functions.Function0[Int]].invoke()
    val squareRef = FunctionHandles.squareRef
    val square = squareRef.asInstanceOf[kotlin.jvm.functions.Function1[Int, Int]]
    val r1 = square.invoke(7) // 49
    val r2 = f2.asInstanceOf[kotlin.jvm.functions.Function2[Int, Int, Int]].invoke(3, 4)
    f0.getName + "|" + r0 + "|" + f1.getName + "|" + r1 + "|" + f2.getName + "|" + r2
  }
}
