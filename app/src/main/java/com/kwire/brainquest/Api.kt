package com.kwire.brainquest

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Talks to the online database (same one the app screen uses). Call from a background thread. */
object Api {
    private const val BASE = "https://xcgnmirhqgjgkuawldic.supabase.co/rest/v1/rpc/"
    private const val KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6InhjZ25taXJocWdqZ2t1YXdsZGljIiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTc5MzA4OTMsImV4cCI6MjExMzUwNjg5M30.YDJxbGcLFDm5MlBkAemyqkp-ryOv6lkhNv8WCILeFO8"

    fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun call(name: String, body: JSONObject): String {
        val c = URL(BASE + name).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 15000
            c.readTimeout = 15000
            c.doOutput = true
            c.setRequestProperty("apikey", KEY)
            c.setRequestProperty("Authorization", "Bearer $KEY")
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val ok = c.responseCode in 200..299
            val text = (if (ok) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            if (!ok) throw RuntimeException(text)
            return text
        } finally {
            c.disconnect()
        }
    }

    /** Returns (done, total) for today's quests, or null if it could not be checked. */
    fun todayProgress(code: String): Pair<Int, Int>? = try {
        val json = JSONObject(call("bq_kid_today", JSONObject().put("p_code", code).put("p_date", today())))
        val tasks = json.getJSONArray("tasks")
        var done = 0
        for (i in 0 until tasks.length()) if (tasks.getJSONObject(i).optBoolean("done")) done++
        Pair(done, tasks.length())
    } catch (e: Exception) {
        null
    }

    /** True only for the parent code. */
    fun isParent(code: String): Boolean = try {
        call("bq_is_parent", JSONObject().put("p_code", code.trim().uppercase(Locale.US))).trim() == "true"
    } catch (e: Exception) {
        false
    }
}
