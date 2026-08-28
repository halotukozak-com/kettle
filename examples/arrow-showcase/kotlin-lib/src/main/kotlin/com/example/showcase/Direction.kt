package com.example.showcase

/**
 * A Kotlin enum class — Kettle emits this as a real Scala 3 `enum`: `values`, `valueOf`, `fromOrdinal`,
 * `.ordinal`, and exhaustive `match` all work exactly as they would against a native Scala 3 enum (proven
 * by `EnumRuntimeRoundTripTest` in `kettle-compiler-plugin`).
 */
enum class Direction { NORTH, SOUTH, EAST, WEST }

/** A top-level function over the enum, exposed the same way [describePoint]/[area] are. */
fun opposite(direction: Direction): Direction =
    when (direction) {
        Direction.NORTH -> Direction.SOUTH
        Direction.SOUTH -> Direction.NORTH
        Direction.EAST -> Direction.WEST
        Direction.WEST -> Direction.EAST
    }
