package kettle.zincbump

data class Ledger(val entries: Int) {
    fun total(): Int = entries * 10
}
