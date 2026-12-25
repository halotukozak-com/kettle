// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. Rows are written to CSV text with a quoted field and read back.
import com.jsoizo.kotlincsv.reader.CsvReader
import com.jsoizo.kotlincsv.writer.CsvWriter

@main def use(): Unit =
  val rows = java.util.List.of(java.util.List.of("a", "b,c"), java.util.List.of("1", "2"))
  val text = new CsvWriter().writeAll(rows)
  assert(text.contains("\"b,c\""))

  val parsed = new CsvReader().readAll(text)
  assert(parsed == rows)
  println("kotlin-csv: ok")
