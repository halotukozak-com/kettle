package kettle.consumer.kotlincsv

import com.jsoizo.kotlincsv.CsvReaderDslKt

object CsvDslProbe:
  def run: String = CsvReaderDslKt.csvReader().readAll("a,b").toString
