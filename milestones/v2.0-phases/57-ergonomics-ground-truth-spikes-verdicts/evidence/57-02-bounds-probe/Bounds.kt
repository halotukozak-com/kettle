interface A { fun a(): String }
interface B { fun b(): String }
abstract class Base

object MethodAB { fun <T> pick(t: T): T where T : A, T : B = t }
object MethodBA { fun <T> pick(t: T): T where T : B, T : A = t }

class ClassAB<T>(val value: T) where T : A, T : B { fun echo(t: T): T = t }
class ClassBA<T>(val value: T) where T : B, T : A { fun echo(t: T): T = t }

object MethodMixedInterfaceFirst { fun <T> pick(t: T): T where T : A, T : Base = t }
object MethodMixedClassFirst { fun <T> pick(t: T): T where T : Base, T : A = t }

object MethodFBoundPlusInterface { fun <T> pick(t: T): T where T : Comparable<T>, T : A = t }

object ControlUnbounded { fun <T> pick(t: T): T = t }
object ControlSingleBound { fun <T : A> pick(t: T): T = t }
