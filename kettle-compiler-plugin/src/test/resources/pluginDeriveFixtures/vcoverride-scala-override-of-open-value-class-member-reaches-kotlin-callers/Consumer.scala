package kettle.consumer.vcopen

import kettle.sample.*

final class InheritingBase extends Base

final class ScalaBase extends Base {
  override def handle(o: Ordinal): String = "scala(" + super.handle(o) + ")"

  override def next(): Ordinal = Ordinal(super.next().v + 100)

  override def tag(t: Tag): Tag = Tag("scala(" + super.tag(t).s + ")")

  override def find(hit: Boolean): Named[Int] = if (hit) null else super.find(true)

  override def wrap(w: Wrapper[String]): String = "scala(" + super.wrap(w) + ")"
}

final class ScalaLeaf extends KotlinMiddle {
  override def handle(o: Ordinal): String = "scala(" + super.handle(o) + ")"
}

final class InheritingGreeter extends Greeter

final class ScalaGreeter extends Greeter {
  override def greet(o: Ordinal): String = "scala(" + super.greet(o) + ")"

  override def pick(): Ordinal = Ordinal(super.pick().v + 100)
}

final class ScalaLoudGreeter extends LoudGreeter {
  override def greet(o: Ordinal): String = "scala(" + super.greet(o) + ")"
}

object Consumer {
  private def base(b: Base): String = {
    List(b.run(4), b.handle(Ordinal(5)), b.next().v.toString, b.search()).mkString(";")
  }

  private def greeter(g: Greeter): String = {
    List(drive(g), g.greet(Ordinal(5)), g.pick().v.toString).mkString(";")
  }

  def run: String = {
    List(
      base(new Base),
      base(new InheritingBase),
      base(new ScalaBase),
      base(new KotlinLeaf),
      base(new ScalaLeaf),
      greeter(new KotlinGreeter),
      greeter(new KotlinSuperGreeter),
      greeter(new KotlinLoudGreeter),
      greeter(new InheritingGreeter),
      greeter(new ScalaGreeter),
      greeter(new ScalaLoudGreeter)
    ).mkString("|")
  }
}
