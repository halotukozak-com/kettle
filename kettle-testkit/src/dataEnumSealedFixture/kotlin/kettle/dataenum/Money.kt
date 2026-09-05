package kettle.dataenum

/** CPARITY-02: a plain data class, >=2 properties, one of them reference-typed (String) so the derived
 *  jar's real kotlinc constructor still calls Intrinsics.checkNotNullParameter at execution time. */
data class Money(val amount: Int, val currency: String)

/** The Open Question 1 variant: a data class that USER-OVERRIDES toString. The probe (task 3) needs a
 *  member Kotlin would otherwise synthesize but here did not, to see whether MemberKind distinguishes them. */
data class Ratio(val numerator: Int, val denominator: Int) {
    override fun toString(): String = "$numerator/$denominator"
}
