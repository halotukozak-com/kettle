package kettle.consumer.kclassnullablejar

import halotukozak.kettle.runtime.reflect.{KClassOf, KTypeOf}
import java.util.List as JList
import kettle.sample.{User, expected, expectedJava}
import kotlin.reflect.KClass

object Consumer {
  private def of[T](using k: KClassOf[T]): KClass[?] = k

  private def javaOf[T](using k: KClassOf[T]): Class[?] = kotlin.jvm.JvmClassMappingKt.getJavaClass(k).nn

  private def forwardedNullable[T](using KTypeOf[T]): KClass[?] = of[T | Null]

  def run: String = {
    val macroClasses = List[KClass[?]](
      of[User | Null],
      of[Int | Null],
      of[JList[User] | Null],
      of[Array[Int] | Null],
      forwardedNullable[User],
      forwardedNullable[JList[User]],
      of[String | Null],
      of[Array[String | Null] | Null]
    )
    val kotlinClasses = expected()
    val classes = macroClasses.zipWithIndex
      .map { (c, i) =>
        val k: Any = kotlinClasses.get(i)
        s"$i:${c == k}:${c.hashCode == k.hashCode}"
      }
      .mkString("|")

    val macroJava = List[Class[?]](
      javaOf[User | Null],
      javaOf[Int | Null],
      javaOf[JList[User] | Null],
      javaOf[Array[Int] | Null]
    )
    val kotlinJava = expectedJava()
    val java = macroJava.zipWithIndex.map { (c, i) => s"j$i:${c == kotlinJava.get(i)}" }.mkString("|")

    s"$classes|$java"
  }
}
