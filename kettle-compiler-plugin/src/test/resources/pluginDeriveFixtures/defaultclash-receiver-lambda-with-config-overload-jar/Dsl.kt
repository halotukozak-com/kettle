package kettle.sample

class Builder {
    var delimiter: Char = ','
}

class Reader(val delimiter: Char)

class ReaderConfig(val delimiter: Char = ',')

fun reader(init: Builder.() -> Unit = {}): Reader = Builder().apply(init).let { Reader(it.delimiter) }

fun reader(config: ReaderConfig): Reader = Reader(config.delimiter)
