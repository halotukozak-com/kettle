package kettle.sample

sealed interface Builder {
    sealed interface WithDate : Builder {
        fun day(): String
    }

    sealed interface WithAll : WithDate
}

internal interface AbstractWithDate : Builder.WithDate {
    override fun day(): String = "day"
}

internal class Format {
    class Impl : AbstractWithDate, Builder.WithAll
}

object Builders {
    fun dated(): Builder.WithDate = Format.Impl()
}
