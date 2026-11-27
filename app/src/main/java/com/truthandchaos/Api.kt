package com.truthandchaos

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// Put YOUR website address here. Keep the "?i=1" at the end (it lets the app pass InfinityFree's browser check).
const val API_URL = "https://truthchaos.talk4fun.net/tc-api/api.php?i=1"

class ApiError(message: String) : Exception(message)

object Api {
    suspend fun call(action: String, params: Map<String, String>): JSONObject = withContext(Dispatchers.IO) {
        if (API_URL.contains("YOUR-SITE")) throw ApiError("Server address is not set in the app yet.")
        val all = HashMap<String, String>(params)
        all["action"] = action
        val body = all.entries.joinToString("&") {
            URLEncoder.encode(it.key, "UTF-8") + "=" + URLEncoder.encode(it.value, "UTF-8")
        }
        val conn = URL(API_URL).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 10000
            conn.readTimeout = 10000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) TruthAndChaos")
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            try {
                JSONObject(text)
            } catch (e: Exception) {
                throw ApiError("The server sent an unexpected reply. Check the server address and files.")
            }
        } finally {
            conn.disconnect()
        }
    }
}
