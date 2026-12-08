package kettle.sample

sealed class Maybe {
    object Empty : Maybe()

    data class Full(val value: Int) : Maybe()
}

sealed interface Tone

object High : Tone

object Low : Tone
