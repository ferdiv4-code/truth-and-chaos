package com.truthandchaos

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

const val API_URL = "https://truthchaos.talk4fun.net/tc-api/api.php"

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

object Api {
    suspend fun call(action: String, params: Map<String, String>): JSONObject =
        withContext(Dispatchers.IO) {
            if (API_URL.contains("YOUR-SITE")) {
                throw ApiError("Server address is not set.")
            }

            val all = HashMap<String, String>(params)
            all["action"] = action

            val query = all.entries.joinToString("&") {
                URLEncoder.encode(it.key, "UTF-8") + "=" +
                    URLEncoder.encode(it.value, "UTF-8")
            }

            val conn = URL("$API_URL?$query").openConnection() as HttpURLConnection

            try {
                conn.requestMethod = "GET"
                conn.connectTimeout = 15000
                conn.readTimeout = 15000
                conn.setRequestProperty("Accept", "application/json")
                conn.setRequestProperty("User-Agent", "TruthAndChaos/1.0")

                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val response = stream?.bufferedReader()?.use { it.readText() } ?: ""

                val parsed = parseJson(response)

                if (parsed == null) {
                    val snippet = response.replace(Regex("\\s+"), " ").take(200)
                    throw ApiError("Bad reply (HTTP $code): $snippet")
                }

                parsed
            } finally {
                conn.disconnect()
            }
        }
}
