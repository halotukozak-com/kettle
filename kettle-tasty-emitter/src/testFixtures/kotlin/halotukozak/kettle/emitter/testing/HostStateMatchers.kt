package halotukozak.kettle.emitter.testing

import io.kotest.assertions.withClue
import io.kotest.matchers.equals.shouldEqual

/** The facade's inherited state equals the host's own: a real copy, not a fabricated value. */
infix fun <T> T.shouldBeCopyOfHostState(host: T) {
    withClue("the facade's inherited state must be a real copy of the host's, not a fabricated value") {
        this shouldEqual host
    }
}
