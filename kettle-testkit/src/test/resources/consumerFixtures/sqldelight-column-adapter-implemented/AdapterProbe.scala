package kettle.consumer.sqldelight

import app.cash.sqldelight.ColumnAdapter

object AdapterProbe:
  def run: String =
    val adapter = new ColumnAdapter[String, java.lang.Long]:
      def decode(databaseValue: java.lang.Long): String = s"id-$databaseValue"
      def encode(value: String): java.lang.Long = java.lang.Long.valueOf(value.length.toLong)
    s"${adapter.decode(java.lang.Long.valueOf(7L))} ${adapter.encode("abcd")}"
