package kettle.consumer.kotlinpoet

import com.squareup.kotlinpoet.ClassName

object ClassNameProbe:
  def run: String =
    val name = ClassName.bestGuess("com.example.Greeter")
    s"${name.packageName}|${name.simpleName}|${name.canonicalName}"
