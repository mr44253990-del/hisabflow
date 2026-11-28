package com.rakibul.hisabflow

import com.rakibul.hisabflow.data.ai.CloudAiClient
import com.rakibul.hisabflow.data.ai.MiniJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * Unit tests for MiniJson and the cloud-reply entry parser (Agent D, v1.2).
 * No network is used here — these test parsing only.
 */
class CloudAiParsingTest {

    private val now: Long = Calendar.getInstance().apply {
        set(2026, Calendar.NOVEMBER, 28, 12, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private val client = CloudAiClient()

    @Test
    fun `miniJson parses nested objects and arrays`() {
        val root = MiniJson.parse(
            """{"data":[{"id":"a:free","pricing":{"prompt":"0","completion":"0"}}]}"""
        ) as MiniJson.Value.Obj
        val item = root.arr("data")!!.items[0] as MiniJson.Value.Obj
        assertEquals("a:free", item.str("id"))
        assertEquals("0", item.obj("pricing")!!.str("prompt"))
    }

    @Test
    fun `miniJson handles escapes and unicode`() {
        val root = MiniJson.parse("""{"text":"খাবার \u09e7\u09e6"}""") as MiniJson.Value.Obj
        assertEquals("খাবার ৭৬", root.str("text"))
    }

    @Test
    fun `miniJson extractJson finds an array inside prose`() {
        val extracted = MiniJson.extractJson(
            "Here you go: [{\"type\":\"EXPENSE\",\"amount_taka\":500}] done."
        )
        assertEquals("[{\"type\":\"EXPENSE\",\"amount_taka\":500}]", extracted)
    }

    @Test
    fun `cloud entries parse from a JSON array reply`() {
        val reply = """
            [{"type":"EXPENSE","amount_taka":500,"category":"Food",
              "date":"2026-11-28","title":"Lunch","note":"with friends"},
             {"type":"INCOME","amount_taka":1000,"category":"Salary",
              "date":"2026-11-27","title":"Salary","note":""}]
        """.trimIndent()
        val entries = client.parseCloudEntries(reply, now)
        assertEquals(2, entries?.size)
        val first = entries!![0]
        assertEquals("EXPENSE", first.type)
        assertEquals(500_00L, first.amountMinor)
        assertEquals("Food", first.categoryName)
        assertEquals("Lunch", first.title)
        assertEquals(1000_00L, entries[1].amountMinor)
        assertEquals("INCOME", entries[1].type)
    }

    @Test
    fun `cloud entries ignore bad rows and reject zero amounts`() {
        val reply = """
            [{"type":"EXPENSE","amount_taka":0,"category":"Food","date":"2026-11-28"},
             {"type":"EXPENSE","category":"Food","date":"2026-11-28"},
             {"type":"EXPENSE","amount_taka":250.5,"category":"Transport","date":"2026-11-28"}]
        """.trimIndent()
        val entries = client.parseCloudEntries(reply, now)
        assertEquals(1, entries?.size)
        assertEquals(250_50L, entries!![0].amountMinor)
    }

    @Test
    fun `cloud entries return null for non-JSON replies`() {
        assertNull(client.parseCloudEntries("Sorry, I cannot help with that.", now))
        assertNull(client.parseCloudEntries("", now))
    }

    @Test
    fun `cloud entries return empty list for an empty array`() {
        assertTrue(client.parseCloudEntries("[]", now)?.isEmpty() == true)
    }
}
