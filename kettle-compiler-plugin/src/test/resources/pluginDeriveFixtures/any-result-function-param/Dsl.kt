package kettle.sample

fun keep(n: Int, d: Int = 1, block: (Int) -> Any): String = block(n + d).toString()

fun plain(n: Int, block: (Int) -> Any): String = block(n).toString()

fun curried(n: Int, d: Int = 1, block: (Int) -> Any): String = block(n * d).toString()

fun nullableResult(block: (Int) -> Any?): String = block(7).toString()

fun twoArgs(block: (Int, String) -> Any): String = block(2, "x").toString()

fun noArgs(block: () -> Any): String = block().toString()
