package kettle.monoalias
expect class Clock { fun now(): Long }
expect class Lock { fun lock(); fun unlock(); fun isLocked(): Boolean }
fun stamp(c: Clock): String = "t=" + c.now()
