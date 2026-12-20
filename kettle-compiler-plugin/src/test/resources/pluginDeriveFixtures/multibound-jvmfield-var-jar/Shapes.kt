package kettle.sample

class Ranked<T>(@JvmField var value: T) where T : Comparable<T>, T : java.io.Serializable
