package kettle.companionidentity

interface Named {
    fun name(): String
}

abstract class Owner {
    companion object : Named {
        override fun name(): String = "companion"
    }
}

interface Factory {
    companion object Fac : Named {
        override fun name(): String = "fac"
    }
}

fun isOwnerCompanion(a: Any): Boolean = a === Owner.Companion

fun isFactoryCompanion(a: Any): Boolean = a === Factory.Fac

fun nameOf(n: Named): String = n.name()
