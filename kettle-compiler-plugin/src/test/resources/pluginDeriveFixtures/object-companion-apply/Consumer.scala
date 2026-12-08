package kettle.consumer.companionapply
import kettle.companionapply.*

object Consumer:
  def run: String =
    val counters = List(new Counter(3).start, Counter(4).start, Counter("abc").start, new Counter("ab", 5).start, Counter.zero().start)
    val widgets = List(Widget(2).w + Widget(2).h, new Widget(2, 5).h, Widget.square(4).h)
    val boxes = List(Box(7).value, new Box("s").value, Box.of("x").value)
    val identity = List(isCounterCompanion(Counter), isCounterCompanion(Counter.Companion), isWidgetCompanion(Widget), isBoxCompanion(Box), isTaggedCompanion(Tagged), isTaggedCompanion(Tagged.Companion))
    counters.mkString(",") + "|" + widgets.mkString(",") + "|" + boxes.mkString(",") + "|" + identity.mkString(",") + "|" + nameOf(Tagged) + "," + new Tagged("t").tag
