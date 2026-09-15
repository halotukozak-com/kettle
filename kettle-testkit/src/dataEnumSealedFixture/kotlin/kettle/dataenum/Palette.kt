package kettle.dataenum

/** Exercises the KEnumEntry.hasBodyOverride ASM fallback: >=3 entries, GREEN carries a BODY, which
 *  kotlinc compiles to a synthetic `kettle/dataenum/Palette$GREEN` class listed in Palette's own ASM
 *  InnerClasses attribute (MEASURED — same pattern as `Color$GREEN`). Parameterless by construction:
 *  EnumRuntimeBacking is scoped to parameterless enums (its own KDoc). */
enum class Palette {
    RED,
    GREEN {
        override fun label(): String = "vivid green"
    },
    BLUE,
    ;

    open fun label(): String = "plain"
}

/** A deliberately MINIMAL enum with no bodied entry and no declared member. The
 *  `values`/`fromOrdinal` bar is proven on THIS one regardless of what the bodied-entry path does, so a
 *  hasBodyOverride emission surprise can never take the whole requirement down with it. */
enum class Suit { HEARTS, SPADES, CLUBS }
