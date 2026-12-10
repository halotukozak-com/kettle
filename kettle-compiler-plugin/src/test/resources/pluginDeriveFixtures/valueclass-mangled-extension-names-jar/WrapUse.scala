package kettle.consumer

import kettle.sample.{Outcome, Tag, Wrap, bump, combine, mapValue, valueOr, withWrap}

object WrapUse:
  def run: String =
    val w = Wrap(4)
    val ok = Outcome.ok(20)
    val doubled = valueOr(mapValue(ok)((x: Int) => x * 2))((_: Nothing) => 0)
    List(bump(w)(3).v, combine(w, Wrap(5)), withWrap(new Tag("t"))(w), doubled).mkString("|")
