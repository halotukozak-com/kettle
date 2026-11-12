import spike.{Meters, ShapesKt}

// Scala source cannot spell a hyphenated JVM name (backticks encode '-' as $minus), so the host
// method is reached by reflection; the real emitter writes the exact name into bytecode.
object BareT:
  private def host(name: String): java.lang.reflect.Method =
    classOf[ShapesKt].getMethod(name, java.lang.Double.TYPE)

  def bareT[T](m: Double): T = host("bareT-JAkde8s").invoke(null, Double.box(m)).asInstanceOf[T]
  def bareTInt[T](m: Double): T = host("bareTInt-JAkde8s").invoke(null, Double.box(m)).asInstanceOf[T]
  def bareTMeters[T](m: Double): T = host("bareTMeters-JAkde8s").invoke(null, Double.box(m)).asInstanceOf[T]

  def main(args: Array[String]): Unit =
    println(s"descriptor bareT = ${host("bareT-JAkde8s").getReturnType.getName}")
    println(s"descriptor bareTInt = ${host("bareTInt-JAkde8s").getReturnType.getName}")
    println(s"descriptor bareTMeters = ${host("bareTMeters-JAkde8s").getReturnType.getName}")
    val s: String = bareT[String](1.5)
    val i: Int = bareTInt[Int](2.0)
    val boxed: Meters = bareTMeters[Meters](3.0)
    println(s"T=String -> $s; T=Int -> $i; T=Meters -> ${boxed.getClass.getName} v=${boxed.getV}")
    println(s"kotlin callers: ${ShapesKt.callStr()} ${ShapesKt.callInt()} ${ShapesKt.callMeters()}")
