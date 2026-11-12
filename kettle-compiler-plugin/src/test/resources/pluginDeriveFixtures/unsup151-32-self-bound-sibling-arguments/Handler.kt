package kettle.sample

interface Matcher<R, F> {
    fun match(r: R): F
}

class Length : Matcher<String, Int> {
    override fun match(r: String): Int = r.length
}

class Handler<R, F, Self : Matcher<R, F>>(val matcher: Self) {
    fun handle(r: R): F = matcher.match(r)
}
