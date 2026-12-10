package kettle.sample

class Config private constructor(
    val dialect: String,
    val skipEmpty: Boolean,
    val insufficient: Int,
    val excess: Int,
    val nullIndicator: Int,
    val ignoreWhitespace: Boolean,
) {
    constructor(
        dialect: String = "csv",
        skipEmpty: Boolean = false,
        insufficient: Int = 1,
        excess: Int = 2,
        nullIndicator: Int = 3,
    ) : this(dialect, skipEmpty, insufficient, excess, nullIndicator, false)

    constructor(
        dialect: String = "csv",
        skipEmpty: Boolean = false,
        insufficient: Int = 1,
        excess: Int = 2,
    ) : this(dialect, skipEmpty, insufficient, excess, 30, false)

    fun describe(): String = "$dialect:$skipEmpty:$insufficient:$excess:$nullIndicator"
}
