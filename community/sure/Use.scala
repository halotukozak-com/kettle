// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library.
import sure.*

@main def use(): Unit =
  val blank = Message.NotBlank
  assert(blank.key == "validation.notBlank")
  assert(blank.toString == "must not be blank")
  assert(blank.render(null) == "must not be blank")
  val custom = Message("validation.custom", List("a"), "custom text")
  assert(custom.args == List("a"))
  assert(custom.render(key => if key == "validation.custom" then "translated" else null) == "translated")

  val field = ValidationError.Field("user.name", blank)
  assert(field.toString == "user.name: must not be blank")
  assert(ValidationError.Element("tags", 2, blank).toString == "tags[2]: must not be blank")
  assert(ValidationError.Root(blank).message == blank)

  val invalid = ValidationResult.Invalid(field)
  assert(invalid.errors == List(field))
  assert(invalid != ValidationResult.Valid)

  val empty = Validator.empty[String]()
  assert(empty.validate("anything") == ValidationResult.Valid)
  assert(empty.failFast().validate("anything") == ValidationResult.Valid)
  assert(empty.accumulating().nullable().validate(null) == ValidationResult.Valid)
  assert(empty.validate(null) == ValidationResult.Invalid(ValidationError.Root(Message.NotNull)))
  println("sure: ok")
