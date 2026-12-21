package kettle.consumer

import kettle.sample.*

object Run {
  def run: String =
    List(
      topPick("a"),
      topReversed("b"),
      topArray(Array("c", "d")),
      "".blankOr(() => "blank"),
      "x".blankOr(() => "blank"),
      Picker.pick("e"),
      new Holder().pick("f"),
      new Holder().larger("g", "h")
    ).mkString("|")
}
