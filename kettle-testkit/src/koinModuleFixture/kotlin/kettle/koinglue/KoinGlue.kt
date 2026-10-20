package kettle.koinglue

import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module

/**
 * A plain target type for the real, reified `single<T>{}` DSL to register -- never derived, never Kettle,
 * consumed purely as plain compiled bytecode.
 */
data class Greeter(val message: String)

/**
 * Builds a real [Module] via koin-core's own real, reified `single<T>{}` registration DSL inside a real
 * kotlinc compilation -- the only way to register a binding, since neither `single` nor `factory` has a
 * non-reified public overload. Registers a default binding and a qualifier-scoped sibling so the consumer
 * proof can exercise both the plain and the qualifier-based non-reified retrieval paths.
 */
fun buildGreeterModule(): Module = module {
    single<Greeter> { Greeter("hello from koin") }
    single<Greeter>(qualifier = named("alt")) { Greeter("alt hello") }
}
