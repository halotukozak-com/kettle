package kettle.sample

@JvmInline
value class Meters(val raw: Int)

interface Props {
    var size: UInt
    var height: Meters
}

fun grow(props: Props): String {
    props.size = props.size + 1u
    props.height = Meters(props.height.raw + 10)
    return "${props.size},${props.height.raw}"
}

abstract class Base {
    abstract var count: UInt
    fun tick(): String {
        count += 1u
        return count.toString()
    }
}

private class KotlinProps : Props {
    override var size: UInt = 100u
    override var height: Meters = Meters(200)
}

fun kotlinProps(): Props = KotlinProps()
