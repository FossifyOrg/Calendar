package org.fossify.calendar.models

import org.fossify.calendar.helpers.SOURCE_CONTACT_ANNIVERSARY
import org.fossify.calendar.helpers.SOURCE_CONTACT_BIRTHDAY
import org.fossify.calendar.helpers.SOURCE_IMPORTED_ICS
import org.fossify.calendar.helpers.SOURCE_SIMPLE_CALENDAR
import org.junit.Assert.assertEquals
import org.junit.Test

class EventCalDAVEventIdTest {
    private fun eventId(source: String, importId: String) =
        Event(id = 1L, source = source, importId = importId).getCalDAVEventId()

    @Test
    fun caldavEventReturnsItsProviderId() {
        assertEquals(1234L, eventId("Caldav-5", "Caldav-5-1234"))
    }

    @Test
    fun contactIdIsNoProviderId() {
        assertEquals(0L, eventId(SOURCE_CONTACT_BIRTHDAY, "1234"))
        assertEquals(0L, eventId(SOURCE_CONTACT_ANNIVERSARY, "1234"))
    }

    @Test
    fun uidOfImportedFileIsNoProviderId() {
        assertEquals(0L, eventId(SOURCE_IMPORTED_ICS, "meeting-1234"))
        assertEquals(0L, eventId(SOURCE_IMPORTED_ICS, "-1234"))
        // exported from a synced calendar, then imported into a local one
        assertEquals(0L, eventId(SOURCE_IMPORTED_ICS, "Caldav-5-1234"))
    }

    @Test
    fun localEventHasNoProviderId() {
        assertEquals(0L, eventId(SOURCE_SIMPLE_CALENDAR, "1234"))
        assertEquals(0L, eventId(SOURCE_SIMPLE_CALENDAR, "Caldav-5-1234"))
    }

    @Test
    fun eventWithoutCalendarHasNoProviderId() {
        assertEquals(0L, eventId("Caldav-0", "Caldav-0-1234"))
    }

    @Test
    fun foreignUidInSyncedCalendarIsNoProviderId() {
        // an imported event that was moved to a synced calendar keeps its UID until it is stored there
        assertEquals(0L, eventId("Caldav-5", "meeting-1234"))
        assertEquals(0L, eventId("Caldav-5", "Caldav-7-1234"))
        assertEquals(0L, eventId("Caldav-5", "1234"))
        assertEquals(0L, eventId("Caldav-5", ""))
    }
}
