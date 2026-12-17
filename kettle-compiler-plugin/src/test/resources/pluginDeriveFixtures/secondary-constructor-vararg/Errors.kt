package kettle.sample

sealed interface ValidationError

data class Missing(val field: String) : ValidationError

data class Invalid(val errors: List<ValidationError>) {
    constructor(head: ValidationError, vararg t: ValidationError) : this(listOf(head, *t))
}
