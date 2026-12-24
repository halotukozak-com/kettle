package kettle.hostedcompanion

class Widget {
    companion object {
        class Deep(val d: Int) {
            companion object {
                fun mk(): Deep = Deep(5)
            }
        }
    }
}
