package kettle.sample

class AuthConfig {
    val log = StringBuilder()
}

class BasicConfig(val name: String?, val description: String?) {
    var realm: String = "r"
}

fun AuthConfig.basic(name: String? = null, configure: BasicConfig.() -> Unit) {
    basic(name, description = null, configure)
}

fun AuthConfig.basic(name: String? = null, description: String? = null, configure: BasicConfig.() -> Unit) {
    val config = BasicConfig(name, description).apply(configure)
    log.append("${config.name}:${config.description}:${config.realm};")
}
