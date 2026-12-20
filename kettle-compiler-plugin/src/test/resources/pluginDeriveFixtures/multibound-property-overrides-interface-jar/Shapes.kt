package kettle.sample

interface HasValue<T> { val value: T }

class Ranked<T>(override val value: T) : HasValue<T> where T : Comparable<T>, T : java.io.Serializable
