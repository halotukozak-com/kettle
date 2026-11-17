package kettle.sample

val String?.lengthOrMinusOne: Int
    get() = this?.length ?: -1
