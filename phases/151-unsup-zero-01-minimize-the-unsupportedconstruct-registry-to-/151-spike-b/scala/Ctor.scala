import java.lang.reflect.Method

// Reflection stands in for emitted bytecode: Scala source cannot spell hyphenated JVM names.
object Ctor:
  private def m(cls: String, name: String, arg: Class[?]): Method =
    Class.forName(cls).getDeclaredMethod(name, arg)

  private def tryCall(label: String, method: Method, arg: AnyRef): Unit =
    val r =
      try s"returned ${method.invoke(null, arg)}"
      catch case e: IllegalAccessException => "IllegalAccessException"
    println(s"$label: modifiers=${java.lang.reflect.Modifier.toString(method.getModifiers)} -> $r")

  def main(args: Array[String]): Unit =
    val int = java.lang.Integer.TYPE
    tryCall("Pub.constructor-impl", m("spike.Pub", "constructor-impl", int), Int.box(1))
    tryCall("Internal.constructor-impl", m("spike.Internal", "constructor-impl", int), Int.box(2))
    tryCall("Priv.constructor-impl", m("spike.Priv", "constructor-impl", int), Int.box(3))
    tryCall("Priv.access$constructor-impl", m("spike.Priv", "access$constructor-impl", int), Int.box(4))
    val box = m("spike.Box", "constructor-impl", classOf[Object])
    println(s"Box.constructor-impl param=${box.getParameterTypes.head.getName} ret=${box.getReturnType.getName}")
    println(s"Box<String> -> ${box.invoke(null, "s")}  Box<Int> -> ${box.invoke(null, Int.box(5))} (${box.invoke(null, Int.box(5)).getClass.getName})")
    val boxImpl = Class.forName("spike.Box").getDeclaredMethod("box-impl", classOf[Object])
    println(s"Box.box-impl(Object) -> ${boxImpl.invoke(null, "s").getClass.getName}")
