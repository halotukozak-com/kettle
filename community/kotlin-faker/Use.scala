// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. A faker is built from a seeded configuration and asked for a name.
import io.github.serpro69.kfaker.{Faker, FakerConfig}

@main def use(): Unit =
  val config = FakerConfig.Companion.builder().withRandomSeed(42L).build()
  assert(config.locale == "en")

  val faker = new Faker(config)
  assert(faker.name.firstName().nonEmpty)
  println("kotlin-faker: ok")
