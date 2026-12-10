package com.kartik.studentorganizer

import com.kartik.studentorganizer.core.model.ReminderLead
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderLeadTest {

    @Test
    fun `storage values round trip`() {
        ReminderLead.entries.forEach { lead ->
            assertEquals(lead, ReminderLead.fromStorage(lead.name))
        }
    }

    @Test
    fun `missing or unknown storage falls back to day before`() {
        assertEquals(ReminderLead.DAY_BEFORE, ReminderLead.fromStorage(null))
        assertEquals(ReminderLead.DAY_BEFORE, ReminderLead.fromStorage(""))
        assertEquals(ReminderLead.DAY_BEFORE, ReminderLead.fromStorage("WHENEVER"))
    }

    @Test
    fun `labels are the short chip text`() {
        assertEquals("Day before", ReminderLead.DAY_BEFORE.label)
        assertEquals("Morning of", ReminderLead.MORNING_OF.label)
        assertEquals("Hour before", ReminderLead.HOUR_BEFORE.label)
    }
}
