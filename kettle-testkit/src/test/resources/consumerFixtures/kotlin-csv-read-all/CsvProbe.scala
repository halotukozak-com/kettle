package kettle.consumer.kotlincsv

import com.jsoizo.kotlincsv.reader.CsvReader

object CsvProbe:
  def run: String =
    val rows = new CsvReader().readAll("name,age\nada,36\nlin,41")
    s"${rows.size}|${rows.get(1)}"
