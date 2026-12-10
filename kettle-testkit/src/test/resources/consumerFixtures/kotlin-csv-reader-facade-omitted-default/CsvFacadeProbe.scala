package kettle.consumer.kotlincsv

import com.jsoizo.kotlincsv.csvReader

object CsvFacadeProbe:
  def run: String = csvReader().readAll("a,b").toString
