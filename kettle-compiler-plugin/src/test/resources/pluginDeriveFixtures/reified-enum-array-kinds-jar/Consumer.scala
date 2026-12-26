package kettle.consumer.enumarraykinds

import java.util.concurrent.TimeUnit
import kettle.sample.{enumNames, parseEnum, nulls, pairOf, toArray, kotlinDirect}

object Consumer {
  def run: String = {
    val nullsOfString = nulls[String](2)
    val pair = pairOf[String]("a", "b")
    val ints = toArray[Integer](java.util.List.of(Integer.valueOf(1), Integer.valueOf(2), Integer.valueOf(3)))
    val fromScala = List(
      enumNames[TimeUnit]().toString,
      parseEnum[TimeUnit]("SECONDS").toString,
      nullsOfString.getClass.getSimpleName + java.util.Arrays.toString(nullsOfString.asInstanceOf[Array[Object]]),
      pair.getClass.getSimpleName + java.util.Arrays.toString(pair.asInstanceOf[Array[Object]]),
      ints.getClass.getSimpleName + java.util.Arrays.toString(ints.asInstanceOf[Array[Object]])
    ).mkString("|")
    fromScala + "#" + kotlinDirect()
  }
}
