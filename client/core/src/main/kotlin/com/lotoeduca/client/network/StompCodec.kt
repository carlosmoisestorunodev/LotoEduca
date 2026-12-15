package com.lotoeduca.client.network

object StompCodec {

    private const val NULL_TERMINATOR = '\u0000'

    fun encode(frame: StompFrame): String {
        val builder = StringBuilder()
        builder.append(frame.command).append('\n')

        val effectiveHeaders = LinkedHashMap(frame.headers)
        if (frame.command.equals("SEND", ignoreCase = true)
            && effectiveHeaders.keys.none { it.equals("content-type", ignoreCase = true) }
        ) {
            effectiveHeaders["content-type"] = "application/json"
        }

        for ((key, value) in effectiveHeaders) {
            builder.append(key).append(':').append(value).append('\n')
        }

        builder.append('\n')
        if (frame.body.isNotEmpty()) {
            builder.append(frame.body)
        }
        builder.append(NULL_TERMINATOR)
        return builder.toString()
    }

    fun decode(rawMessage: String): StompFrame? {
        if (rawMessage.isEmpty() || rawMessage.trim('\r', '\n', NULL_TERMINATOR).isEmpty()) {
            return null
        }

        val nullIdx = rawMessage.indexOf(NULL_TERMINATOR)
        val withoutNull = if (nullIdx >= 0) rawMessage.substring(0, nullIdx) else rawMessage
        val trimmedLeading = withoutNull.trimStart('\r', '\n')
        if (trimmedLeading.isEmpty()) {
            return null
        }

        val crlfSeparator = trimmedLeading.indexOf("\r\n\r\n")
        val lfSeparator = trimmedLeading.indexOf("\n\n")

        val headerSection: String
        val body: String
        when {
            lfSeparator >= 0 && (crlfSeparator < 0 || lfSeparator < crlfSeparator) -> {
                headerSection = trimmedLeading.substring(0, lfSeparator)
                body = trimmedLeading.substring(lfSeparator + 2)
            }
            crlfSeparator >= 0 -> {
                headerSection = trimmedLeading.substring(0, crlfSeparator)
                body = trimmedLeading.substring(crlfSeparator + 4)
            }
            else -> {
                headerSection = trimmedLeading
                body = ""
            }
        }

        val lines = headerSection.replace("\r\n", "\n").split('\n')
        val command = lines.firstOrNull()?.trim().orEmpty()
        if (command.isEmpty()) {
            return null
        }

        val headers = LinkedHashMap<String, String>()
        for (i in 1 until lines.size) {
            val line = lines[i]
            if (line.isEmpty()) continue
            val colonIdx = line.indexOf(':')
            if (colonIdx > 0) {
                val key = line.substring(0, colonIdx)
                val value = line.substring(colonIdx + 1)
                headers[key] = value
            }
        }

        return StompFrame(command = command, headers = headers, body = body)
    }

    fun connect(host: String = "localhost"): StompFrame =
        StompFrame(
            command = "CONNECT",
            headers = mapOf(
                "accept-version" to "1.2",
                "host" to host,
                "heart-beat" to "10000,10000"
            )
        )

    fun subscribe(id: String, destination: String): StompFrame =
        StompFrame(
            command = "SUBSCRIBE",
            headers = mapOf(
                "id" to id,
                "destination" to destination
            )
        )

    fun unsubscribe(id: String): StompFrame =
        StompFrame(
            command = "UNSUBSCRIBE",
            headers = mapOf("id" to id)
        )

    fun send(destination: String, jsonBody: String = "{}"): StompFrame =
        StompFrame(
            command = "SEND",
            headers = mapOf(
                "destination" to destination,
                "content-type" to "application/json"
            ),
            body = jsonBody
        )

    fun disconnect(): StompFrame = StompFrame(command = "DISCONNECT")
}
