package kettle.sample

fun pick(first: Int, second: Int): String = "short:$first:$second"

fun pick(first: Int, second: Int, fakeArgument: Unit = Unit): String = "long:$first:$second"
