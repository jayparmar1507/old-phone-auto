package com.andrerinas.openheadunit.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateSchedulePolicyTest {
    private val now = 1_800_000_000_000L

    @Test fun `first check is due`() = assertTrue(UpdateSchedulePolicy.isDue(now, 0L))

    @Test fun `a recent check is not repeated`() =
        assertFalse(UpdateSchedulePolicy.isDue(now, now - UpdateSchedulePolicy.INTERVAL_MS + 1))

    @Test fun `due again after the interval`() =
        assertTrue(UpdateSchedulePolicy.isDue(now, now - UpdateSchedulePolicy.INTERVAL_MS))

    @Test fun `a clock set back does not block checks`() = assertTrue(UpdateSchedulePolicy.isDue(now, now + 1))
}
