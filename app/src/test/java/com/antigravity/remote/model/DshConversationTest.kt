package com.antigravity.remote.model

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class DshConversationTest {
    @Test fun engineAndSessionAreOptional() {
        val legacy = Json.decodeFromString<RemoteConversation>("""{"id":"a"}""")
        assertFalse(legacy.isDshEngine)
        assertNull(legacy.dshSessionId)
        val direct = Json.decodeFromString<RemoteConversation>(
            """{"id":"b","engine":"dsh","dshSessionId":"session-123"}"""
        )
        assertTrue(direct.isDshEngine)
        assertEquals("session-123", direct.dshSessionId)
        val tagged = Json.decodeFromString<RemoteConversation>(
            """{"id":"c","metadata":{"tags":["engine:dsh"]}}"""
        )
        assertTrue(tagged.isDshEngine)
    }
}
