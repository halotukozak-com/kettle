package kettle.corrupt

/**
 * A concrete subclass in a SEPARATE file, so [AbstractNoCompanion]'s own `.tasty`
 * keeps its ABSTRACT-terminated shape. It OVERRIDES every inherited member explicitly rather than
 * inheriting the default body — deliberately, so this fixture is immune to a separate,
 * still-unfixed defect where concrete open methods get wrongly marked abstract in derived TASTY,
 * which would otherwise make a Scala consumer reject this class as needing to be abstract.
 *
 * The single constructor `val tag` is load-bearing infrastructure, NOT part of the reproduction: the real
 * production `DerivedJarAssembler` hard-`check`s that at least one runtime-backing sidecar
 * (`*.kettle-backing`) is emitted for the whole jar or `RuntimeBackingPass` would silently no-op
 * (`DerivedJarAssembler.kt` step 5). A jar containing ONLY [AbstractNoCompanion] + a property-less
 * `ConcreteImpl` produces no sidecar at all and never reaches the `.tasty` stage. One plain constructor
 * property gives THIS class (a separate `.tasty`, unrelated to the reproduction) a `PLAIN_ACCESSORS`
 * spec, satisfying that guard. [AbstractNoCompanion] stays byte-for-byte untouched.
 */
class ConcreteImpl(val tag: String) : AbstractNoCompanion() {
    override fun describe(): String = tag
}
