package com.truthandchaos

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

// Your server address. Keep the "?i=1" at the end.
const val API_URL = "https://truthchaos.talk4fun.net/tc-api/api.php?i=1"

class ApiError(message: String) : Exception(message)

private fun parseJson(text: String): JSONObject? {
    val a = text.indexOf('{')
    val b = text.lastIndexOf('}')
    if (a < 0 || b <= a) return null
    return try {
        JSONObject(text.substring(a, b + 1))
    } catch (e: Exception) {
        null
    }
}

private fun hexToBytes(s: String): ByteArray =
    ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

// InfinityFree shows a small "browser check" page to apps. It hides a cookie value
// inside an AES puzzle; solving it here lets the app through like a normal browser.
private fun solveChallenge(html: String): String? {
    val parts = Regex("toNumbers\\(\"([0-9a-fA-F]+)\"\\)").findAll(html).map { it.groupValues[1] }.toList()
    if (parts.size < 3) return null
    return try {
        val cipher = Cipher.getInstance("AES/CBC/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(hexToBytes(parts[0]), "AES"),
            IvParameterSpec(hexToBytes(parts[1]))
        )
        cipher.doFinal(hexToBytes(parts[2])).joinToString("") { "%02x".format(it) }
    } catch (e: Exception) {
        null
    }
}

object Api {
    private var testCookie: String? = null

    private fun post(body: String): Pair<Int, String> {
        val conn = URL(API_URL).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 10000
            conn.readTimeout = 10000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
            val c = testCookie
            if (c != null) conn.setRequestProperty("Cookie", "__test=$c")
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            return Pair(code, text)
        } finally {
            conn.disconnect()
        }
    }

    suspend fun call(action: String, params: Map<String, String>): JSONObject = withContext(Dispatchers.IO) {
        val all = HashMap<String, String>(params)
        all["action"] = action
        val body = all.entries.joinToString("&") {
            URLEncoder.encode(it.key, "UTF-8") + "=" + URLEncoder.encode(it.value, "UTF-8")
        }
        var reply = post(body)
        var parsed = parseJson(reply.second)
        if (parsed == null && reply.second.contains("aes.js")) {
            val cookie = solveChallenge(reply.second)
            if (cookie != null) {
                testCookie = cookie
                reply = post(body)
                parsed = parseJson(reply.second)
            }
        }
        if (parsed == null) {
            val snippet = reply.second.replace(Regex("\\s+"), " ").take(160)
            throw ApiError("Bad reply from server (HTTP " + reply.first + "): " + snippet)
        }
        parsed
    }
}
