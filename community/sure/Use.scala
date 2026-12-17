// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library.
import sure.*

@main def use(): Unit =
  val blank = Message.NotBlank
  assert(blank.key == "validation.notBlank")
  assert(blank.toString == "must not be blank")
  assert(blank.render(null) == "must not be blank")
  val custom = Message("validation.custom", java.util.List.of("a"), "custom text")
  assert(custom.args == java.util.List.of("a"))
  assert(custom.render((key, _) => if key == "validation.custom" then "translated" else null) == "translated")

  val field = ValidationError.Field("user.name", blank)
  assert(field.toString == "user.name: must not be blank")
  assert(ValidationError.Element("tags", 2, blank).toString == "tags[2]: must not be blank")
  assert(ValidationError.Root(blank).message == blank)
  assert(ValidationError.Field("user.name", blank).message == blank)

  val invalid = ValidationResult.Invalid(java.util.List.of(field: ValidationError))
  assert(invalid.errors == java.util.List.of(field: ValidationError))
  assert(invalid != ValidationResult.Valid)

  val empty = Validator.empty[String]()
  assert(empty.validate("anything") == ValidationResult.Valid)
  assert(empty.failFast().validate("anything") == ValidationResult.Valid)
  assert(empty.accumulating().nullable().validate(null) == ValidationResult.Valid)
  assert(empty.validate(null) == ValidationResult.Invalid(java.util.List.of(ValidationError.Root(Message.NotNull): ValidationError)))
  println("sure: ok")
