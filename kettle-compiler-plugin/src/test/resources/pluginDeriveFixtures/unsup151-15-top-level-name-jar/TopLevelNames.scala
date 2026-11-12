package kettle.consumer.names

import kettle.sample.{`parses empty input`, `plus-one`, größe, `mixed name with spaces`, `shout it`}

object TopLevelNames {
  def run: String =
    List(
      `parses empty input`().toString,
      `plus-one`(1).toString,
      größe().toString,
      `mixed name with spaces`("n", 3),
      "ab".`shout it`()
    ).mkString("|")
}
