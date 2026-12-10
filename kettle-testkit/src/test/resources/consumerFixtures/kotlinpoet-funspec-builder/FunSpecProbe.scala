package kettle.consumer.kotlinpoet

import com.squareup.kotlinpoet.FunSpec

object FunSpecProbe:
  def run: String =
    val spec = FunSpec.builder("greet").addStatement("println(%S)", Array[Object]("hello")).build()
    spec.toString.trim.replace("\n", "/")
