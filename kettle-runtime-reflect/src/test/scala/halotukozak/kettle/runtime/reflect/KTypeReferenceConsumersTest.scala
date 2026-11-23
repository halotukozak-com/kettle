package halotukozak.kettle.runtime.reflect

import com.fasterxml.jackson.core.`type`.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper
import java.lang.reflect.Type
import java.util.{List as JList, Map as JMap}
import kotlinx.serialization.SerializersKt
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class KTypeReferenceConsumersTest:
  private val mapper = new ObjectMapper

  private def jacksonRef[T](using reference: KTypeReference[T]): TypeReference[T] = new TypeReference[T]:
    override def getType: Type = reference.javaType

  private def parsed[T](json: String)(using KTypeReference[T]): T = mapper.readValue[T](json, jacksonRef[T])

  private def decoded[T](json: String)(using reference: KTypeReference[T]): Any =
    Json.Default.decodeFromString(SerializersKt.serializer(reference.kType), json)

  @Test
  def `Jackson reads nested generics with boxed elements`(): Unit =
    assertEquals(
      "{a=[1, 2], b=[]}",
      parsed[JMap[String, JList[Int]]]("""{"a":[1,2],"b":[]}""").toString,
    )

  @Test
  def `Jackson receives boxed element types`(): Unit = assertEquals(
    "java.util.Map<java.lang.String, java.util.List<java.lang.Integer>>",
    jacksonRef[JMap[String, JList[Int]]].getType.getTypeName,
  )

  @Test
  def `Jackson reads an array of generic lists`(): Unit =
    assertEquals(
      List(List("x"), List("y", "z")),
      parsed[Array[JList[String]]]("""[["x"],["y","z"]]""").toList.map(_.toArray.toList),
    )

  @Test
  def `Jackson reads a primitive array`(): Unit =
    assertEquals(List(1, 2, 3), parsed[Array[Int]]("[1,2,3]").toList)

  @Test
  def `Jackson reads a star projection as untyped elements`(): Unit =
    assertEquals("[1, x]", parsed[JList[?]]("""[1,"x"]""").toString)

  @Test
  def `kotlinx serialization decodes nested generics`(): Unit =
    assertEquals("{a=[1, 2], b=[]}", decoded[JMap[String, JList[Int]]]("""{"a":[1,2],"b":[]}""").toString)

  @Test
  def `kotlinx serialization decodes an object array`(): Unit =
    assertEquals(List("a", "b"), decoded[Array[String]]("""["a","b"]""").asInstanceOf[Array[String]].toList)

  @Test
  def `kotlinx serialization decodes a primitive array`(): Unit =
    assertEquals(List(1, 2), decoded[Array[Int]]("[1,2]").asInstanceOf[Array[Int]].toList)

  @Test
  def `kotlinx serialization refuses a star projection like kotlinc's typeOf`(): Unit =
    assertThrows(classOf[IllegalArgumentException], () => decoded[JList[?]]("[]"))
