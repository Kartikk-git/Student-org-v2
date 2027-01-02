package com.kartik.studentorganizer

import com.kartik.studentorganizer.core.remote.AttendanceSessionDto
import com.kartik.studentorganizer.core.remote.NoteDto
import com.kartik.studentorganizer.core.remote.PollDto
import com.kartik.studentorganizer.core.remote.PortalException
import com.kartik.studentorganizer.core.remote.PortalJson
import com.kartik.studentorganizer.core.remote.PortalModule
import com.kartik.studentorganizer.core.remote.QrTokenDto
import com.kartik.studentorganizer.core.remote.arr
import com.kartik.studentorganizer.core.remote.buildPortalPayload
import com.kartik.studentorganizer.core.remote.buildPortalRequestBody
import com.kartik.studentorganizer.core.remote.decodeJsonList
import com.kartik.studentorganizer.core.remote.field
import com.kartik.studentorganizer.core.remote.fieldList
import com.kartik.studentorganizer.core.remote.int
import com.kartik.studentorganizer.core.remote.looksLikePortalNetworkFailure
import com.kartik.studentorganizer.core.remote.string
import com.kartik.studentorganizer.core.remote.stringList
import com.kartik.studentorganizer.core.remote.toPortalException
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PortalDataTest {

    @Test
    fun `payload carries op and converts typed values`() {
        val payload = buildPortalPayload(
            op = "start_session",
            params = mapOf(
                "subject_id" to "s-1",
                "goal_minutes" to 45,
                "focus_mode" to true,
                "date" to LocalDate.of(2027, 1, 2),
                "time" to LocalTime.of(9, 30),
                "entries" to listOf(mapOf("student_id" to "u-1", "status" to "PRESENT")),
                "note" to null,
            ),
        )

        assertEquals("start_session", payload["op"]?.jsonPrimitive?.content)
        assertEquals("s-1", payload["subject_id"]?.jsonPrimitive?.content)
        assertEquals(45, payload["goal_minutes"]?.jsonPrimitive?.intOrNull)
        assertEquals(true, payload["focus_mode"]?.jsonPrimitive?.booleanOrNull)
        assertEquals("2027-01-02", payload["date"]?.jsonPrimitive?.content)
        assertEquals("09:30", payload["time"]?.jsonPrimitive?.content)
        val entry = payload["entries"]!!.jsonArray[0].jsonObject
        assertEquals("u-1", entry["student_id"]?.jsonPrimitive?.content)
        assertEquals("PRESENT", entry["status"]?.jsonPrimitive?.content)
        assertEquals(JsonNull, payload["note"])
    }

    @Test
    fun `request body pairs module with payload`() {
        val body = buildPortalRequestBody(
            PortalModule.ATTENDANCE,
            buildPortalPayload("mark_attendance", mapOf("qr_payload" to "cn1.x.y.z", "device_id" to "dev")),
        )
        assertEquals("attendance", body["module"]?.jsonPrimitive?.content)
        val payload = body["payload"]!!.jsonObject
        assertEquals("mark_attendance", payload["op"]?.jsonPrimitive?.content)
        assertEquals("dev", payload["device_id"]?.jsonPrimitive?.content)
    }

    @Test
    fun `json helpers read optional fields without throwing`() {
        val obj = PortalJson.parseToJsonElement(
            """{"ok":true,"count":3,"name":"Ada","missing":null,"items":[{"id":"a"},{"id":"b"}],"tags":["x","y"]}"""
        ).jsonObject

        assertEquals(true, obj["ok"]?.jsonPrimitive?.booleanOrNull)
        assertEquals(3, obj.int("count"))
        assertEquals("Ada", obj.string("name"))
        assertNull(obj.string("missing"))
        assertNull(obj.int("nope"))
        assertEquals(listOf("a", "b"), obj.fieldList<IdOnly>("items").map { it.id })
        assertEquals(listOf("x", "y"), obj.arr("tags")?.stringList())
    }

    @Test
    fun `dto decoding tolerates missing optional columns`() {
        val note = PortalJson.decodeFromJsonElement(
            NoteDto.serializer(),
            PortalJson.parseToJsonElement(
                """{"id":"n1","title":"Rotational motion","body":"Key formulas","attachments":[{"path":"p"}],"subject_name":"Physics"}"""
            ),
        )
        assertEquals("n1", note.id)
        assertEquals("Rotational motion", note.title)
        assertEquals("Physics", note.subjectName)
        assertEquals(1, note.attachments.jsonArray.size)
        assertEquals("STUDENT_PRIVATE", note.kind)
        assertEquals(1, note.revision)
    }

    @Test
    fun `session counts parse from jsonb counts`() {
        val session = PortalJson.decodeFromJsonElement(
            AttendanceSessionDto.serializer(),
            PortalJson.parseToJsonElement(
                """{"id":"s1","offering_id":"o1","counts":{"present":12,"absent":3,"manual":1}}"""
            ),
        )
        assertEquals(12, session.countPresent)
        assertEquals(3, session.countAbsent)
        assertEquals(1, session.countManual)
        assertEquals(0, session.countOffline)
    }

    @Test
    fun `poll selection reads option ids and effective status`() {
        val poll = PortalJson.decodeFromJsonElement(
            PollDto.serializer(),
            PortalJson.parseToJsonElement(
                """{"id":"p1","question":"Best lab slot?","status":"OPEN","effective_status":"CLOSED","my_selection":["o1"]}"""
            ),
        )
        assertEquals("CLOSED", poll.liveStatus)
        assertEquals(listOf("o1"), poll.selectedOptionIds)
    }

    @Test
    fun `decodeJsonList skips rows with the wrong shape`() {
        val element = PortalJson.parseToJsonElement("""[{"id":"a"},{"nope":1},"bad"]""")
        val decoded = decodeJsonList<IdOnly>(element)
        assertEquals(listOf("a"), decoded.map { it.id })
    }

    @Test
    fun `qr token rotation seconds fall back to a sane default`() {
        assertEquals(15, QrTokenDto(rotationSec = 0).rotationSeconds)
        assertEquals(20, QrTokenDto(rotationSec = 20).rotationSeconds)
    }

    @Test
    fun `network failures map to a friendly offline message`() {
        val mapped = IOException("socket closed").toPortalException()
        assertEquals("NETWORK", mapped.code)
        assertTrue(mapped.userMessage.contains("Can't reach ClassNest"))
        assertTrue(IOException("x").looksLikePortalNetworkFailure())
        assertFalse(IllegalStateException("x").looksLikePortalNetworkFailure())
    }

    @Test
    fun `existing portal exceptions pass through unchanged`() {
        val original = PortalException("That QR code expired. Scan the fresh one.", "QR_EXPIRED")
        val same = original.toPortalException()
        assertTrue(original === same)
    }

    @Test
    fun `generic failures map to a safe generic message`() {
        val mapped = IllegalStateException("kaboom internal detail").toPortalException()
        assertEquals("PORTAL_ERROR", mapped.code)
        assertEquals("Something went wrong. Please try again.", mapped.userMessage)
        assertFalse(mapped.userMessage.contains("kaboom"))
    }

    @Test
    fun `nested field decoders return null for absent or invalid values`() {
        val obj = JsonObject(mapOf("ok" to JsonPrimitive(true), "bad" to JsonArray(emptyList())))
        assertNull(obj.field<IdOnly>("missing"))
        assertNull(obj.field<IdOnly>("bad"))
        assertNull(obj.field<QrTokenDto>("ok"))
    }
}

@kotlinx.serialization.Serializable
private data class IdOnly(val id: String)
