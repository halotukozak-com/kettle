package halotukozak.kettle.mapper

import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test

/**
 * The omittable-subset enumeration of default-argument overloads is capped at
 * [KotlinToScala3Mapper.MAX_DEFAULT_SUBSET_CANDIDATES] candidates: up to the cap every subset is produced, past
 * it only the single-drop siblings remain, so a signature with many defaulted parameters cannot blow up.
 */
class DefaultOverloadSubsetCapTest {
    private val cap = KotlinToScala3Mapper.MAX_DEFAULT_SUBSET_CANDIDATES

    // The empty suffix plus distinct single-index suffixes, so every candidate set is distinct.
    private fun suffixes(count: Int): List<Set<Int>> = listOf(emptySet<Int>()) + (1 until count).map { setOf(100 + it) }

    @Test
    fun `the cap is 64`() {
        cap shouldEqual 64
    }

    @Test
    fun `exactly at the cap every subset is enumerated`() {
        val sets = defaultOverloadDroppedIndexSets(listOf(0), suffixes(cap))

        sets shouldHaveSize cap
        sets.toSet() shouldHaveSize cap
        sets.first() shouldEqual setOf(0)
    }

    @Test
    fun `one candidate above the cap only the size-1 subsets remain`() {
        val sets = defaultOverloadDroppedIndexSets(listOf(0), suffixes(cap + 1))

        sets shouldEqual listOf(setOf(0))
    }

    @Test
    fun `below the cap with several defaulted parameters all subsets are produced`() {
        // 2^6 - 1 = 63 candidates with the empty suffix only: 6 single drops and 57 larger subsets.
        val indices = listOf(0, 1, 2, 3, 4, 5)
        val sets = defaultOverloadDroppedIndexSets(indices, suffixes(1))

        sets shouldHaveSize 63
        sets.toSet() shouldHaveSize 63
        sets.take(6) shouldEqual indices.reversed().map { setOf(it) }
        sets.drop(6).all { it.size >= 2 } shouldEqual true
    }

    @Test
    fun `above the cap with several defaulted parameters only the size-1 subsets are produced`() {
        // 2^7 - 1 = 127 candidates: past the cap, one single drop per defaulted parameter and nothing else.
        val indices = listOf(0, 1, 2, 3, 4, 5, 6)
        val sets = defaultOverloadDroppedIndexSets(indices, suffixes(1))

        sets shouldEqual indices.reversed().map { setOf(it) }
    }

    @Test
    fun `suffixes multiply the candidate count towards the cap`() {
        // 3 defaulted parameters give 7 subsets; with 9 suffixes that is 63 candidates, with 10 it is 70, past the cap.
        val indices = listOf(0, 1, 2)

        defaultOverloadDroppedIndexSets(indices, suffixes(9)).size shouldEqual 63
        defaultOverloadDroppedIndexSets(indices, suffixes(10)) shouldEqual indices.reversed().map { setOf(it) }
    }

    @Test
    fun `among equally large sets the one keeping the earlier parameter comes first`() {
        val sets = defaultOverloadDroppedIndexSets(listOf(0, 1, 2), suffixes(1))

        sets shouldEqual listOf(
            setOf(2),
            setOf(1),
            setOf(0),
            setOf(1, 2),
            setOf(0, 2),
            setOf(0, 1),
            setOf(0, 1, 2),
        )
    }

    @Test
    fun `no non-trailing defaulted parameter yields no sets`() {
        defaultOverloadDroppedIndexSets(emptyList(), suffixes(cap + 1)) shouldEqual emptyList<Set<Int>>()
    }
}
