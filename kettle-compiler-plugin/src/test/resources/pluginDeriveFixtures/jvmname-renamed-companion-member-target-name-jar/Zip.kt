package kettle.sample

class Res<out E, out A>(val value: A?, val error: E?)

class Zip {
    companion object {
        fun <E, A, B, Z> zipOrAccumulate(a: Res<E, A>, b: Res<E, B>, f: (A, B) -> Z): String =
            "plain:" + f(a.value!!, b.value!!)

        @JvmName("zipOrAccumulateList")
        fun <E, A, B, Z> zipOrAccumulate(a: Res<List<E>, A>, b: Res<List<E>, B>, f: (A, B) -> Z): String =
            "list:" + f(a.value!!, b.value!!)

        fun <A> describe(item: Res<String, A>, render: (A) -> String): String = "res:" + render(item.value!!)

        @JvmName("describeList")
        fun <A> describe(item: Res<List<String>, A>, render: (A) -> String): String = "list:" + render(item.value!!)
    }
}
