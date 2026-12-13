package kettle.consumer.datetime

import kotlinx.datetime.*

object InstantProbe:
  def run: String =
    val local = LocalDateTime(1970, 1, 1, 0, 1, 0, 0)
    val instant = local.toInstant(TimeZone.UTC)
    s"${instant.toEpochMilliseconds()} ${instant.toLocalDateTime(TimeZone.UTC)}"
