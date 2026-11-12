package spike.client

@main def run(): Unit =
  println(Use.tag())
  println(Use.mode())
  println(Use.all())
  println(Use.pick(spike.Outer.Mode.B))
