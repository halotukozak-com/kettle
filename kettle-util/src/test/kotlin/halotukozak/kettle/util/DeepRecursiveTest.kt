package halotukozak.kettle.util

import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import org.junit.jupiter.api.Test

class DeepRecursiveTest {
    private val isEven2: DeepRecursiveFunction2<Int, String, Boolean> = DeepRecursiveFunction { [n, tag] ->
        n == 0 || callRecursive(isOdd2, n - 1, tag)
    }

    private val isOdd2: DeepRecursiveFunction2<Int, String, Boolean> = DeepRecursiveFunction { [n, tag] ->
        n != 0 && callRecursive(isEven2, n - 1, tag)
    }

    private val isEven3: DeepRecursiveFunction3<Int, String, Long, Boolean> = DeepRecursiveFunction { [n, tag, step] ->
        n == 0 || callRecursive(isOdd3, n - 1, tag, step)
    }

    private val isOdd3: DeepRecursiveFunction3<Int, String, Long, Boolean> = DeepRecursiveFunction { [n, tag, step] ->
        n != 0 && callRecursive(isEven3, n - 1, tag, step)
    }

    @Test
    fun `a two-argument mutual pair runs 20000 deep on a 256 KiB stack`() {
        onSmallStack(STACK_BYTES) {
            isEven2(DEPTH, "x").shouldBeTrue()
            isEven2(DEPTH + 1, "x").shouldBeFalse()
            isOdd2(DEPTH + 1, "x").shouldBeTrue()
        }
    }

    @Test
    fun `a three-argument mutual pair runs 20000 deep on a 256 KiB stack`() {
        onSmallStack(STACK_BYTES) {
            isEven3(DEPTH, "x", 1L).shouldBeTrue()
            isEven3(DEPTH + 1, "x", 1L).shouldBeFalse()
            isOdd3(DEPTH + 1, "x", 1L).shouldBeTrue()
        }
    }
}

private const val STACK_BYTES = 262144L
private const val DEPTH = 20000
