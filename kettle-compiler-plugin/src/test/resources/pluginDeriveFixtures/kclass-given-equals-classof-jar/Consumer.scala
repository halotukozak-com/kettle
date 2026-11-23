package kettle.consumer.kclassgivenjar

import halotukozak.kettle.runtime.reflect.KClassOf
import java.util.{List as JList, Map as JMap, Set as JSet}
import kettle.sample.{Box, Color, Pair2, Producer, User, expected, expectedJava}
import kotlin.reflect.KClass

object Consumer {
  private def of[T](using k: KClassOf[T]): KClass[?] = k

  private def javaOf[T](using k: KClassOf[T]): Class[?] = kotlin.jvm.JvmClassMappingKt.getJavaClass(k)

  def run: String = {
    val macroClasses = List[KClass[?]](
      of[User],
      of[Box[JList[User]]],
      of[Pair2[User, String]],
      of[Producer[?]],
      of[Color],
      of[kotlin.Pair[User, String]],
      of[Int],
      of[String],
      of[JList[User]],
      of[JMap[String, JList[Int]]],
      of[JSet[User]],
      of[Array[Int]],
      of[Array[String]]
    )
    val kotlinClasses = expected()
    val classes = macroClasses.zipWithIndex
      .map { (c, i) =>
        val k: Any = kotlinClasses.get(i)
        s"$i:${c == k}:${c.hashCode == k.hashCode}"
      }
      .mkString("|")

    val macroJava = List[Class[?]](javaOf[User], javaOf[Int], javaOf[String], javaOf[JList[User]], javaOf[Array[Int]])
    val kotlinJava = expectedJava()
    val java = macroJava.zipWithIndex.map { (c, i) => s"j$i:${c == kotlinJava.get(i)}" }.mkString("|")

    s"$classes|$java"
  }
}
