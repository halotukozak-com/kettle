package kettle.consumer.overrideprop

import kettle.sample.{Message, Named, Plain, Sub, ValidationError}

object Consumer {
  def run: String = {
    val field = ValidationError.Field("f", Message("m"))
    val element = ValidationError.Element(1, Message("e"), "d")
    val viaInterface: ValidationError = ValidationError.Root(Message("r"))
    val named: Named = Sub("s", 2)
    List(
      ValidationError.Root(Message("x")).message == Message("x"),
      field.message.text,
      field.name,
      (element.message == Message("e")),
      element.detail,
      viaInterface.message.text,
      Plain("p").label,
      named.label
    ).mkString("|")
  }
}
