package kettle.consumer.mirror
import kettle.sample.{Point, Shape, Circle, Square}
import scala.deriving.Mirror
import scala.compiletime.{constValue, constValueTuple, erasedValue, summonInline}

trait Show[T]:
  def show(t: T): String

extension [T](t: T) def show(using s: Show[T]): String = s.show(t)

object Show:
  given Show[Int] = (t: Int) => t.toString
  given Show[Double] = (t: Double) => t.toString

  inline def summonAll[T <: Tuple]: List[Show[?]] =
    inline erasedValue[T] match
      case _: EmptyTuple => Nil
      case _: (t *: ts)  => summonInline[Show[t]] :: summonAll[ts]

  inline def derived[T](using m: Mirror.Of[T]): Show[T] =
    val shows = summonAll[m.MirroredElemTypes]
    inline m match
      case _: Mirror.ProductOf[T] =>
        val label = constValue[m.MirroredLabel]
        val names = constValueTuple[m.MirroredElemLabels].productIterator.map(_.toString).toList
        (t: T) =>
          names
            .zip(t.asInstanceOf[Product].productIterator.toList)
            .zip(shows)
            .map { case ((n, v), s) => n + "=" + s.asInstanceOf[Show[Any]].show(v) }
            .mkString(label + "(", ",", ")")
      case s: Mirror.SumOf[T] =>
        (t: T) => shows(s.ordinal(t)).asInstanceOf[Show[Any]].show(t)

object ShowDemo:
  def run: String =
    given Show[Point] = Show.derived
    given Show[Circle] = Show.derived
    given Show[Square] = Show.derived
    given Show[Shape] = Show.derived

    val shapes: List[Shape] = List(Circle(1.5), Square(2.0))
    (Point(3, 4).show +: shapes.map(_.show)).mkString("\n")
