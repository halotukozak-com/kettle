package kettle.consumer.execdefaults

import kettle.sample.*

object Consumer:
  def run: String =
    val tx = new Transaction
    tx.exec("select 1")
    tx.exec("select 2", java.util.List.of(), "q")
    val length = new kotlin.jvm.functions.Function1[String, String]:
      def invoke(s: String): String = s.length.toString
    tx.exec("select 3", transform = length)
