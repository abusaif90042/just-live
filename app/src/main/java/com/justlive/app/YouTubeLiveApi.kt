package com.justlive.app

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

data class YouTubeIngest(val rtmpUrl: String, val streamKey: String, val broadcastId: String)

object YouTubeLiveApi {
    private fun request(url: String, token: String, method: String, body: JSONObject? = null): JSONObject {
        val connection = (URL(url).openConnection() as HttpURLConnection)
        connection.requestMethod = method
        connection.setRequestProperty("Authorization", "Bearer $token")
        connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        connection.connectTimeout = 20000
        connection.readTimeout = 30000
        if (body != null) {
            connection.doOutput = true
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        connection.disconnect()
        if (code !in 200..299) {
            val message = try { JSONObject(response).optJSONObject("error")?.optString("message") } catch (_: Exception) { null }
            throw IllegalStateException("YouTube API ($code): ${message ?: response.take(300)}")
        }
        return JSONObject(response)
    }

    fun createBroadcastAndStream(token: String, title: String, description: String): YouTubeIngest {
        val broadcastBody = JSONObject()
            .put("snippet", JSONObject()
                .put("title", title)
                .put("description", description)
                .put("scheduledStartTime", Instant.now().plusSeconds(90).toString()))
            .put("status", JSONObject()
                .put("privacyStatus", "unlisted")
                .put("selfDeclaredMadeForKids", false))
            .put("contentDetails", JSONObject()
                .put("enableAutoStart", true)
                .put("enableAutoStop", true)
                .put("recordFromStart", true))
        val broadcast = request(
            "https://youtube.googleapis.com/youtube/v3/liveBroadcasts?part=snippet,status,contentDetails",
            token, "POST", broadcastBody
        )
        val broadcastId = broadcast.getString("id")

        val streamBody = JSONObject()
            .put("snippet", JSONObject().put("title", "$title - Just Live"))
            .put("cdn", JSONObject()
                .put("ingestionType", "rtmp")
                .put("resolution", "720p")
                .put("frameRate", "30fps"))
            .put("contentDetails", JSONObject().put("isReusable", false))
        val stream = request(
            "https://youtube.googleapis.com/youtube/v3/liveStreams?part=snippet,cdn,contentDetails",
            token, "POST", streamBody
        )
        val streamId = stream.getString("id")
        val info = stream.getJSONObject("cdn").getJSONObject("ingestionInfo")
        val address = info.getString("ingestionAddress")
        val key = info.getString("streamName")

        request(
            "https://youtube.googleapis.com/youtube/v3/liveBroadcasts/bind?id=$broadcastId&streamId=$streamId&part=id,snippet,contentDetails,status",
            token, "POST"
        )
        return YouTubeIngest(address, key, broadcastId)
    }
}
