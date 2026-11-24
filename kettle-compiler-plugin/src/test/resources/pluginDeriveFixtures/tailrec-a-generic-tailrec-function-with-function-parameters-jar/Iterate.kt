package kettle.tailrec4

tailrec fun <T> iterateUntil(seed: T, step: (T) -> T, done: (T) -> Boolean): T =
    if (done(seed)) seed else iterateUntil(step(seed), step, done)
