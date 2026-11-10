package kettle.consumer.dottedfile
object DottedProbe:
  def run: String =
    val h: kettle.dottedfile.Handler = (n: Int) => "x" + n
    kettle.dottedfile.twice(h, 2) + "|" + kettle.dottedfile.GREETING
