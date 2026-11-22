import kt.KTypeOf
import kotlin.reflect.KType
import fx.*
import java.util.{List as JList, Map as JMap, Set as JSet}

object Matrix:
  var fails = 0
  def row(name: String, mine: KType | Null, exp0: KType | Null): Unit =
    val exp = exp0.nn
    val eq = mine.nn == exp
    val he = mine.nn.hashCode == exp.hashCode
    if !(eq && he) then fails += 1
    println(f"ROW $name%-26s equal=$eq%-5s hash=$he%-5s expected=$exp | macro=$mine")

  def k[T](using t: KTypeOf[T]): KType = t.value
  def fwd[T](using KTypeOf[T]): KType = k[JList[T]]
  def fwdN[T](using KTypeOf[T]): KType = k[JList[T] | Null]
  def fwdPlain[T](using KTypeOf[T]): KType = k[T]
  def fwdNull[T](using KTypeOf[T]): KType = k[T | Null]

  def main(a: Array[String]): Unit =
    row("User", k[User], FxKt.eUser())
    row("List<User>", k[JList[User]], FxKt.eListUser())
    row("List<User?>?", k[JList[User | Null] | Null], FxKt.eNullList())
    row("Map<String,List<Int>>", k[JMap[String, JList[Int]]], FxKt.eMap())
    row("Int", k[Int], FxKt.eInt())
    row("Int? (Int|Null)", k[Int | Null], FxKt.eIntN())
    row("Int? (Integer|Null)", k[java.lang.Integer | Null], FxKt.eIntN())
    row("List<*>", k[JList[?]], FxKt.eStar())
    row("Array<String>", k[Array[String]], FxKt.eArray())
    row("Any (Object)", k[Object], FxKt.eAny())
    row("Outer.Inner", k[Outer.Inner], FxKt.eInner())
    row("Box<User>", k[Box[User]], FxKt.eBox())
    row("String", k[String], FxKt.eString())
    row("String?", k[String | Null], FxKt.eStringN())
    row("Long", k[Long], FxKt.eLong())
    row("Boolean", k[Boolean], FxKt.eBool())
    row("Set<User>", k[JSet[User]], FxKt.eSet())
    row("Box<List<User>>", k[Box[JList[User]]], FxKt.eNestedBox())
    row("List<out User>", k[JList[? <: User]], FxKt.eOut())
    row("Map<String,User>", k[JMap[String, User]], FxKt.eTwoArgs())
    row("fwd T=User: List<T>", fwd[User], FxKt.eFwdList())
    row("fwd T=User: List<T>?", fwdN[User], FxKt.eFwdListN())
    row("fwd T=List<User>: T", fwdPlain[JList[User]], FxKt.eFwdList())
    row("fwd T=List<User>: T?", fwdNull[JList[User]], FxKt.eFwdListN())
    row("MutableList<User> (read-only produced)", k[JList[User]], FxKt.eMutable())
    println("FAILS=" + fails)
