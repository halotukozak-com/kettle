package kettle.sample

fun Offset(hours: Int = 0, minutes: Int = 0): Offset = Offset.of(hours * 3600 + minutes * 60)
