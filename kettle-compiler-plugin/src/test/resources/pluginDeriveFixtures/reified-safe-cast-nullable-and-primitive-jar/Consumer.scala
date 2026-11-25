package kettle.consumer.safecastnullable

import kettle.sample.{asNullableOrNull, asOrNull, kotlinDirect}

import scala.reflect.ClassTag

object Consumer {
  // A generic caller keeps the result boxed, so a null result stays null even when T is Int.
  private def boxed[T: ClassTag](value: AnyRef | Null): Any = asOrNull[T](value)

  def run: String = {
    val fromScala = List(
      String.valueOf(asNullableOrNull[String]("text")),
      String.valueOf(asNullableOrNull[String](Integer.valueOf(7))),
      String.valueOf(asNullableOrNull[String](null)),
      String.valueOf(asOrNull[Int](Integer.valueOf(7))),
      String.valueOf(boxed[Int]("7")),
      String.valueOf(boxed[Int](java.lang.Long.valueOf(7L))),
      String.valueOf(asOrNull[String | Null]("text")),
      String.valueOf(asOrNull[String | Null](Integer.valueOf(7))),
      String.valueOf(asOrNull[String | Null](null))
    ).mkString(",")
    fromScala + "|" + kotlinDirect()
  }
}
