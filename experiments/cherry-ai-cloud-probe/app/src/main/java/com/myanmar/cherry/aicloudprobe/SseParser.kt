package com.myanmar.cherry.aicloudprobe

import java.io.BufferedReader
import java.io.EOFException

internal object SseParser {
    fun read(reader: BufferedReader, onData: (String) -> Unit) {
        val data = mutableListOf<String>()
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isEmpty()) {
                if (data.isNotEmpty()) {
                    onData(data.joinToString("\n"))
                    data.clear()
                }
            } else if (line.startsWith("data:")) {
                data += line.substring(5).removePrefix(" ")
            }
        }
        if (data.isNotEmpty()) throw EOFException("stream_interrupted")
    }
}
