package kettle.sample

class Provider(val name: String?, val description: String?) {
    var realm: String = "r"
}

class Registry {
    val providers = mutableListOf<Provider>()
}

fun Registry.basic(name: String? = null, configure: Provider.() -> Unit): String =
    basic(name, description = null, configure)

fun Registry.basic(name: String? = null, description: String? = null, configure: Provider.() -> Unit): String {
    val provider = Provider(name, description).apply(configure)
    providers += provider
    return "${provider.name}/${provider.description}/${provider.realm}"
}
