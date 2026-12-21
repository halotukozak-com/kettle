package kettle.consumer.kfunction.star

import kettle.kfunction.star.*

object Consumer {
  def run: String = {
    val square: kotlin.reflect.KFunction[?] = Refs.squareRef
    val built = FuncRef(square)
    val fromCompanion = FuncRef.of(built.function)
    val fromExtension = square.toRef()
    List(built.label(), fromCompanion.function.getName, fromExtension.label(), built == fromExtension).mkString("|")
  }
}
