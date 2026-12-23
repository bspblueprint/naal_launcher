package com.bspblueprint.naal

import com.bspblueprint.naal.saver.Moving
import com.bspblueprint.naal.saver.moving
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LifeTest {
    @Test fun `something moves at every hour, wet or dry`() { for (part in 0..5) for (wet in listOf(true, false)) assertTrue(moving(part, wet).isNotEmpty()) }

    @Test fun `it rains only on wet days, and nothing glows by day`() {
        for (part in 0..5) { assertEquals(false, Moving.RAIN in moving(part, false)); assertEquals(true, Moving.RAIN in moving(part, true)) }
        for (part in 1..3) assertEquals(false, Moving.FIREFLIES in moving(part, false))
        assertEquals(false, Moving.BIRDS in moving(5, false))
    }
}
