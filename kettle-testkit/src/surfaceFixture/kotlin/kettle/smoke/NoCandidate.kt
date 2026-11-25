package kettle.smoke.none

interface Gate

abstract class Base

fun consume(gate: Gate): Int = 0

class Wrapper(val gate: Gate)
