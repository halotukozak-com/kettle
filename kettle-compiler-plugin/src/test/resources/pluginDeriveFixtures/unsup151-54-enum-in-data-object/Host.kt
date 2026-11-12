package kettle.sample

data object Registry {
    enum class Mode(val label: String) {
        FAST("fast"),
        SLOW("slow"),
    }
}
