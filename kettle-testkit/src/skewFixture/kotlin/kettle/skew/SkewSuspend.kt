package kettle.skew

/** A plain top-level suspend fun, in its own file so its facade is never loaded by a non-suspend consumer. */
suspend fun answerLater(): Int = 42
