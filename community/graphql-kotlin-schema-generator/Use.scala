// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. The names of the top level schema objects are built and read back, and
// the library's base exception carries its message.
import com.expediagroup.graphql.generator.TopLevelNames
import com.expediagroup.graphql.generator.exceptions.GraphQLKotlinException

@main def use(): Unit =
  val names = new TopLevelNames("Q", "M", "S")
  assert(names.query == "Q")
  assert(names.mutation == "M")
  assert(names.subscription == "S")
  assert(names == new TopLevelNames("Q", "M", "S"))

  val failure = new GraphQLKotlinException("no schema", null)
  assert(failure.getMessage == "no schema")
  println("graphql-kotlin-schema-generator: ok")
