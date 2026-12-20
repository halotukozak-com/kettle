package kettle.sample

interface HasV<T> { var value: T }

class Ranked<T>(override var value: T) : HasV<T> where T : Comparable<T>, T : java.io.Serializable
