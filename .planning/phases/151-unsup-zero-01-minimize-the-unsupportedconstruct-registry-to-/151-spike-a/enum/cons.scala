object C:
  def main(args: Array[String]): Unit =
    println(p.Mode.A.f()); println(p.Mode.C.f()); println(p.Mode.values().length); println(p.Abs.X.g())
    println(p.Empty.values().length)
    println(p.Mode.A.getClass.getName)
    println(p.Mode.A.getClass.getDeclaredMethods.map(_.getName).sorted.mkString(","))
