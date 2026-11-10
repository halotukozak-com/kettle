package kettle.sample

interface Named {
    val displayName: String
}

interface Aged {
    val age: Int
}

fun <A> combine(a: A): String where A : Named, A : Aged = a.displayName + " (" + a.age + ")"
