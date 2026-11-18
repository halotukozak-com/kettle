package kettle.consumer.sequence

import kotlin.sequences.{Sequence, map, toList}

object ExtensionImportProbe:
  def numbers: Sequence[Integer] = () => java.util.List.of[Integer](1, 2, 3).iterator()

  def run: String =
    val doubled = for x <- numbers yield x * 2
    doubled.toList().toString
