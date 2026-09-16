package com.example.features

// Interface delegation (`class X : Y by z`). kotlinc's own DELEGATED_MEMBER forwarders (an ordinary
// method/property carrying neither ACC_SYNTHETIC nor ACC_BRIDGE) pass Kettle's own member-eligibility
// check unchanged -- interface delegation required ZERO Kettle production code.

interface Repo {
    fun find(id: Int): String

    val count: Int
    var cursor: Int
}

class Backing : Repo {
    override fun find(id: Int): String = "row" + id

    override val count: Int = 3
    override var cursor: Int = 0
}

class Store(b: Backing) : Repo by b
