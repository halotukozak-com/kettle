package kettle.sample

sealed class Reply {
    data class Ok(val code: Int, val text: String) : Reply()
    data class Failed(val reason: String) : Reply()
}
