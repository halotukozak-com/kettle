package kettle.shapefour

object Registry {
    typealias Ref = String
    typealias Names = List<String>

    fun first(names: Names): Ref = names.first()
}
