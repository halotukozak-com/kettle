package kettle.corrupt

/**
 * Phase 30 / CORRUPT-01: a concrete subclass in a SEPARATE file, so [AbstractNoCompanion]'s own `.tasty`
 * keeps its ABSTRACT-terminated shape. It OVERRIDES every inherited member explicitly rather than
 * inheriting the default body — deliberately, so this fixture is immune to Phase 32's separate,
 * still-unfixed ABSTRACT-01 defect (concrete open methods wrongly marked abstract in derived TASTY),
 * which would otherwise make a Scala consumer reject this class as needing to be abstract.
 */
class ConcreteImpl : AbstractNoCompanion() {
    override fun describe(): String = "concrete-impl"
}
