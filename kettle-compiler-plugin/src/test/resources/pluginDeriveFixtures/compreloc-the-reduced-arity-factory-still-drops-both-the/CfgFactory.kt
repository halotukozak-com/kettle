package kettle.sample

fun Cfg(from: Cfg = Cfg.Default, width: Int, build: (StringBuilder) -> Unit = {}): Cfg {
    val sb = StringBuilder(from.tag)
    build(sb)
    return CfgImpl(sb.toString(), width)
}
