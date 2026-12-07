package kettle.sample

interface PlainReq {
    val uri: String
    companion object {
        operator fun invoke(method: String, uri: String, version: String = "HTTP/1.1"): PlainReq = object : PlainReq { override val uri = uri }
    }
}

interface NamedReq {
    val uri: String
    companion object {
        @JvmName("create")
        operator fun invoke(method: String, uri: String, version: String = "HTTP/1.1"): NamedReq = object : NamedReq { override val uri = uri }
    }
}

interface OverloadsReq {
    val uri: String
    companion object {
        @JvmName("create")
        @JvmOverloads
        operator fun invoke(method: String, uri: String, version: String = "HTTP/1.1"): OverloadsReq = object : OverloadsReq { override val uri = uri }
    }
}

interface TwoReq {
    val uri: String
    companion object {
        @JvmName("create")
        @JvmOverloads
        operator fun invoke(method: String, uri: String, version: String = "HTTP/1.1"): TwoReq = object : TwoReq { override val uri = uri }

        @JvmName("create")
        @JvmOverloads
        operator fun invoke(method: String, uri: Int, version: String = "HTTP/1.1"): TwoReq = object : TwoReq { override val uri = uri.toString() }
    }
}

class ClsReq private constructor(val uri: String) {
    companion object {
        operator fun invoke(method: String, uri: String, version: String = "HTTP/1.1"): ClsReq = ClsReq(uri)
        fun make(method: String, uri: String, version: String = "HTTP/1.1"): ClsReq = ClsReq(uri)
    }
}

interface IfaceMake {
    val uri: String
    companion object {
        fun make(method: String, uri: String, version: String = "HTTP/1.1"): IfaceMake = object : IfaceMake { override val uri = uri }
    }
}

object Obj {
    operator fun invoke(method: String, uri: String, version: String = "HTTP/1.1"): String = uri
}
