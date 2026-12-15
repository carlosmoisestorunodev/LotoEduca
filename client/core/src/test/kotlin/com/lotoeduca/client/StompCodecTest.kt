package com.lotoeduca.client

import com.lotoeduca.client.network.StompCodec
import com.lotoeduca.client.network.StompFrame
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StompCodecTest {

    @Test
    fun `should encode and decode CONNECT and SUBSCRIBE frames`() {
        val connectRaw = StompCodec.encode(StompCodec.connect(host = "localhost"))
        assertTrue(connectRaw.endsWith("\u0000"))

        val decodedConnect = StompCodec.decode(connectRaw)
        assertNotNull(decodedConnect)
        assertEquals("CONNECT", decodedConnect!!.command)
        assertEquals("1.2", decodedConnect.headers["accept-version"])
        assertEquals("localhost", decodedConnect.headers["host"])

        val subscribeRaw = StompCodec.encode(StompCodec.subscribe("sub-1", "/topic/room/A7K9M2"))
        assertTrue(subscribeRaw.endsWith("\u0000"))

        val decodedSub = StompCodec.decode(subscribeRaw)
        assertNotNull(decodedSub)
        assertEquals("SUBSCRIBE", decodedSub!!.command)
        assertEquals("sub-1", decodedSub.headers["id"])
        assertEquals("/topic/room/A7K9M2", decodedSub.headers["destination"])
    }

    @Test
    fun `should encode SEND frame with application-json content-type and UTF-8 body`() {
        val jsonBody = """{"playerName":"Sofía Peña","question":"7 × 8","answer":"Hidrógeno / Estaño"}"""
        val frame = StompFrame(
            command = "SEND",
            headers = mapOf("destination" to "/app/room/create"),
            body = jsonBody
        )

        val encoded = StompCodec.encode(frame)
        assertTrue(encoded.endsWith("\u0000"))
        assertTrue(encoded.contains("content-type:application/json"))

        val decoded = StompCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals("SEND", decoded!!.command)
        assertEquals("/app/room/create", decoded.headers["destination"])
        assertEquals("application/json", decoded.headers["content-type"])
        assertEquals(jsonBody, decoded.body)
    }

    @Test
    fun `should decode MESSAGE frame preserving colons in header values and UTF-8 JSON body`() {
        val jsonBody = """{"type":"CARD_CALLED","timestamp":"2026-12-14T23:50:00Z","payload":{"cardId":32,"question":"7 × 8","answer":"Estaño y Oxígeno"}}"""
        val raw = "MESSAGE\n" +
            "destination:/topic/room/A7K9M2\n" +
            "content-type:application/json;charset=UTF-8\n" +
            "server-time:2026-12-14T23:50:00Z\n" +
            "subscription:sub-room-1\n" +
            "\n" +
            jsonBody +
            "\u0000"

        val decoded = StompCodec.decode(raw)
        assertNotNull(decoded)
        assertEquals("MESSAGE", decoded!!.command)
        assertEquals("/topic/room/A7K9M2", decoded.headers["destination"])
        assertEquals("application/json;charset=UTF-8", decoded.headers["content-type"])
        assertEquals("2026-12-14T23:50:00Z", decoded.headers["server-time"])
        assertEquals(jsonBody, decoded.body)
    }

    @Test
    fun `should return null for heartbeats and empty frames`() {
        assertNull(StompCodec.decode("\n"))
        assertNull(StompCodec.decode("\r\n"))
        assertNull(StompCodec.decode(""))
        assertNull(StompCodec.decode("\u0000"))
    }

    @Test
    fun `should encode and decode UNSUBSCRIBE frame`() {
        val raw = StompCodec.encode(StompCodec.unsubscribe("sub-room-1"))
        assertTrue(raw.endsWith("\u0000"))

        val decoded = StompCodec.decode(raw)
        assertNotNull(decoded)
        assertEquals("UNSUBSCRIBE", decoded!!.command)
        assertEquals("sub-room-1", decoded.headers["id"])
    }
}
