package kettle.consumer.sequence

import kotlin.sequences.{Sequence, SequencesKt}

object SequencesKtProbe:
  def numbers: Sequence[Integer] = () => java.util.List.of[Integer](1, 2, 3).iterator()

  def run: String =
    val doubled = SequencesKt.map(numbers, (x: Integer) => Integer.valueOf(x * 2))
    SequencesKt.toList(doubled).toString
