package kettle.sample

abstract class Cfg(val tag: String, val width: Int) {
    companion object Default : Cfg("type", 0)
}

internal class CfgImpl(tag: String, width: Int) : Cfg(tag, width)
