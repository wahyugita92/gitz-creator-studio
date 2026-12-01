
package com.gitz.creatorstudio

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

object YouTubeApi {

    data class ChannelInfo(
        val title: String,
        val subscribers: String,
        val views: String,
        val videos: String
    )

    data class AnalyticsInfo(
        val views: String,
        val watchMinutes: String,
        val averageViewDuration: String,
        val subscribersGained: String
    )

    data class VideoInfo(
        val videoId: String,
        val title: String,
        val description: String,
        val publishedAt: String,
        val thumbnailUrl: String,
        val views: String,
        val likes: String,
        val comments: String,
        val privacyStatus: String
    )

    data class RetentionPoint(
        val elapsedRatio: Double,
        val audienceWatchRatio: Double,
        val relativeRetentionPerformance: Double
    )

    data class BestUploadDay(
        val dayName: String,
        val views: Long,
        val watchMinutes: Double
    )

    private fun mainCallback(action: () -> Unit) {
        Handler(Looper.getMainLooper()).post(action)
    }

    private fun requestJson(
        urlString: String,
        accessToken: String,
        method: String = "GET",
        body: JSONObject? = null
    ): JSONObject {
        val connection =
            URL(urlString).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = method
            connection.connectTimeout = 20000
            connection.readTimeout = 20000
            connection.setRequestProperty(
                "Authorization", "Bearer $accessToken"
            )

            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty(
                    "Content-Type", "application/json; charset=UTF-8"
                )
                connection.outputStream.use {
                    it.write(body.toString().toByteArray(Charsets.UTF_8))
                }
            }

            val status = connection.responseCode
            val response = if (status in 200..299) {
                connection.inputStream.bufferedReader().use { it.readText() }
            } else {
                connection.errorStream?.bufferedReader()?.use {
                    it.readText()
                } ?: "HTTP $status"
            }

            if (status !in 200..299) {
                throw Exception("YouTube API HTTP $status: $response")
            }

            return JSONObject(response)
        } finally {
            connection.disconnect()
        }
    }

    fun fetchMyChannel(
        accessToken: String,
        callback: (Result<ChannelInfo>) -> Unit
    ) {
        Thread {
            try {
                val json = requestJson(
                    "https://www.googleapis.com/youtube/v3/channels" +
                    "?part=snippet,statistics&mine=true",
                    accessToken
                )

                val items = json.getJSONArray("items")
                if (items.length() == 0) {
                    throw Exception("Channel YouTube tidak ditemukan.")
                }

                val channel = items.getJSONObject(0)
                val snippet = channel.getJSONObject("snippet")
                val statistics = channel.getJSONObject("statistics")

                val info = ChannelInfo(
                    title = snippet.optString("title", "Channel YouTube"),
                    subscribers = if (
                        statistics.optBoolean("hiddenSubscriberCount", false)
                    ) "Disembunyikan" else
                        statistics.optString("subscriberCount", "0"),
                    views = statistics.optString("viewCount", "0"),
                    videos = statistics.optString("videoCount", "0")
                )

                mainCallback { callback(Result.success(info)) }
            } catch (e: Exception) {
                mainCallback {
                    callback(Result.failure(e))
                }
            }
        }.start()
    }

    fun fetchAnalytics(
        accessToken: String,
        callback: (Result<AnalyticsInfo>) -> Unit
    ) {
        Thread {
            try {
                val endDate = LocalDate.now()
                val startDate = endDate.minusDays(27)

                val url =
                    "https://youtubeanalytics.googleapis.com/v2/reports" +
                    "?ids=channel%3D%3DMINE" +
                    "&startDate=$startDate" +
                    "&endDate=$endDate" +
                    "&metrics=views,estimatedMinutesWatched," +
                    "averageViewDuration,subscribersGained"

                val json = requestJson(url, accessToken)
                val rows = json.optJSONArray("rows")

                val info = if (rows != null && rows.length() > 0) {
                    val row = rows.getJSONArray(0)
                    AnalyticsInfo(
                        views = row.optString(0, "0"),
                        watchMinutes = row.optString(1, "0"),
                        averageViewDuration = row.optString(2, "0"),
                        subscribersGained = row.optString(3, "0")
                    )
                } else {
                    AnalyticsInfo("0", "0", "0", "0")
                }

                mainCallback { callback(Result.success(info)) }
            } catch (e: Exception) {
                mainCallback { callback(Result.failure(e)) }
            }
        }.start()
    }

    fun fetchMyVideos(
        accessToken: String,
        callback: (Result<List<VideoInfo>>) -> Unit
    ) {
        Thread {
            try {
                val channelJson = requestJson(
                    "https://www.googleapis.com/youtube/v3/channels" +
                    "?part=contentDetails&mine=true",
                    accessToken
                )

                val channelItems = channelJson.getJSONArray("items")
                if (channelItems.length() == 0) {
                    throw Exception("Channel tidak ditemukan.")
                }

                val uploadsPlaylistId = channelItems
                    .getJSONObject(0)
                    .getJSONObject("contentDetails")
                    .getJSONObject("relatedPlaylists")
                    .getString("uploads")

                val playlistJson = requestJson(
                    "https://www.googleapis.com/youtube/v3/playlistItems" +
                    "?part=snippet,contentDetails" +
                    "&playlistId=$uploadsPlaylistId&maxResults=20",
                    accessToken
                )

                val playlistItems = playlistJson.optJSONArray("items")
                val videoIds = mutableListOf<String>()

                if (playlistItems != null) {
                    for (i in 0 until playlistItems.length()) {
                        val id = playlistItems.getJSONObject(i)
                            .getJSONObject("contentDetails")
                            .optString("videoId")

                        if (id.isNotBlank()) videoIds.add(id)
                    }
                }

                if (videoIds.isEmpty()) {
                    mainCallback {
                        callback(Result.success(emptyList()))
                    }
                    return@Thread
                }

                val ids = videoIds.joinToString(",")
                val videosJson = requestJson(
                    "https://www.googleapis.com/youtube/v3/videos" +
                    "?part=snippet,statistics,status&id=$ids",
                    accessToken
                )

                val videoItems = videosJson.optJSONArray("items")
                val videoMap = mutableMapOf<String, JSONObject>()

                if (videoItems != null) {
                    for (i in 0 until videoItems.length()) {
                        val item = videoItems.getJSONObject(i)
                        videoMap[item.optString("id")] = item
                    }
                }

                val videos = videoIds.mapNotNull { id ->
                    val item = videoMap[id] ?: return@mapNotNull null
                    val snippet = item.getJSONObject("snippet")
                    val statistics = item.optJSONObject("statistics")
                    val status = item.optJSONObject("status")
                    val thumbnails = snippet.optJSONObject("thumbnails")

                    val thumbnail =
                        thumbnails?.optJSONObject("high")?.optString("url")
                            ?.takeIf { it.isNotBlank() }
                            ?: thumbnails?.optJSONObject("medium")
                                ?.optString("url")
                            ?: thumbnails?.optJSONObject("default")
                                ?.optString("url")
                            ?: ""

                    VideoInfo(
                        videoId = id,
                        title = snippet.optString("title", "Tanpa judul"),
                        description = snippet.optString("description", ""),
                        publishedAt = snippet.optString("publishedAt", ""),
                        thumbnailUrl = thumbnail,
                        views = statistics?.optString("viewCount", "0") ?: "0",
                        likes = statistics?.optString(
                            "likeCount", "Tidak tersedia"
                        ) ?: "Tidak tersedia",
                        comments = statistics?.optString(
                            "commentCount", "Tidak tersedia"
                        ) ?: "Tidak tersedia",
                        privacyStatus = status?.optString(
                            "privacyStatus", "unknown"
                        ) ?: "unknown"
                    )
                }

                mainCallback { callback(Result.success(videos)) }
            } catch (e: Exception) {
                mainCallback { callback(Result.failure(e)) }
            }
        }.start()
    }

    // AUDIENCE RETENTION PER VIDEO
    fun fetchVideoRetention(
        accessToken: String,
        videoId: String,
        callback: (Result<List<RetentionPoint>>) -> Unit
    ) {
        Thread {
            try {
                val url =
                    "https://youtubeanalytics.googleapis.com/v2/reports" +
                    "?ids=channel%3D%3DMINE" +
                    "&startDate=2000-01-01" +
                    "&endDate=${LocalDate.now()}" +
                    "&dimensions=elapsedVideoTimeRatio" +
                    "&metrics=audienceWatchRatio,relativeRetentionPerformance" +
                    "&filters=video%3D%3D$videoId" +
                    "&sort=elapsedVideoTimeRatio"

                val json = requestJson(url, accessToken)
                val rows = json.optJSONArray("rows")
                val points = mutableListOf<RetentionPoint>()

                if (rows != null) {
                    for (i in 0 until rows.length()) {
                        val row = rows.getJSONArray(i)
                        points.add(
                            RetentionPoint(
                                elapsedRatio = row.optDouble(0, 0.0),
                                audienceWatchRatio = row.optDouble(1, 0.0),
                                relativeRetentionPerformance =
                                    row.optDouble(2, 0.0)
                            )
                        )
                    }
                }

                mainCallback { callback(Result.success(points)) }
            } catch (e: Exception) {
                mainCallback { callback(Result.failure(e)) }
            }
        }.start()
    }

    // ESTIMASI HARI DENGAN PERFORMA PENAYANGAN TERTINGGI
    fun fetchBestUploadDays(
        accessToken: String,
        callback: (Result<List<BestUploadDay>>) -> Unit
    ) {
        Thread {
            try {
                val endDate = LocalDate.now()
                val startDate = endDate.minusDays(89)

                val url =
                    "https://youtubeanalytics.googleapis.com/v2/reports" +
                    "?ids=channel%3D%3DMINE" +
                    "&startDate=$startDate" +
                    "&endDate=$endDate" +
                    "&dimensions=day" +
                    "&metrics=views,estimatedMinutesWatched" +
                    "&sort=day"

                val json = requestJson(url, accessToken)
                val rows = json.optJSONArray("rows")
                val totals = mutableMapOf<String, Pair<Long, Double>>()

                if (rows != null) {
                    for (i in 0 until rows.length()) {
                        val row = rows.getJSONArray(i)
                        val date = LocalDate.parse(
                            row.optString(0),
                            DateTimeFormatter.ISO_LOCAL_DATE
                        )
                        val dayName = date.dayOfWeek.getDisplayName(
                            TextStyle.FULL,
                            Locale("id", "ID")
                        )

                        val old = totals[dayName] ?: Pair(0L, 0.0)
                        totals[dayName] = Pair(
                            old.first + row.optDouble(1, 0.0).toLong(),
                            old.second + row.optDouble(2, 0.0)
                        )
                    }
                }

                val result = totals.map { entry ->
                    BestUploadDay(
                        dayName = entry.key,
                        views = entry.value.first,
                        watchMinutes = entry.value.second
                    )
                }.sortedByDescending { it.views }

                mainCallback { callback(Result.success(result)) }
            } catch (e: Exception) {
                mainCallback { callback(Result.failure(e)) }
            }
        }.start()
    }

    // EDIT JUDUL, DESKRIPSI/CAPTION, DAN TAG VIDEO
    fun updateVideoMetadata(
        accessToken: String,
        videoId: String,
        title: String,
        description: String,
        tags: List<String>,
        callback: (Result<Boolean>) -> Unit
    ) {
        Thread {
            try {
                if (title.isBlank()) {
                    throw Exception("Judul video tidak boleh kosong.")
                }

                val currentJson = requestJson(
                    "https://www.googleapis.com/youtube/v3/videos" +
                    "?part=snippet&id=$videoId",
                    accessToken
                )

                val items = currentJson.getJSONArray("items")
                if (items.length() == 0) {
                    throw Exception("Video tidak ditemukan.")
                }

                val currentSnippet = items.getJSONObject(0)
                    .getJSONObject("snippet")

                val categoryId = currentSnippet.optString("categoryId")
                if (categoryId.isBlank()) {
                    throw Exception("Kategori video tidak ditemukan.")
                }

                val snippet = JSONObject()
                snippet.put("title", title.trim().take(100))
                snippet.put("description", description)
                snippet.put("categoryId", categoryId)

                val finalTags = if (tags.isNotEmpty()) {
                    tags.map { it.trim() }.filter { it.isNotBlank() }
                } else {
                    val oldTags = currentSnippet.optJSONArray("tags")
                    val preserved = mutableListOf<String>()
                    if (oldTags != null) {
                        for (i in 0 until oldTags.length()) {
                            preserved.add(oldTags.optString(i))
                        }
                    }
                    preserved
                }

                if (finalTags.isNotEmpty()) {
                    val tagArray = JSONArray()
                    finalTags.forEach { tagArray.put(it) }
                    snippet.put("tags", tagArray)
                }

                val body = JSONObject()
                body.put("id", videoId)
                body.put("snippet", snippet)

                requestJson(
                    "https://www.googleapis.com/youtube/v3/videos?part=snippet",
                    accessToken,
                    "PUT",
                    body
                )

                mainCallback { callback(Result.success(true)) }
            } catch (e: Exception) {
                mainCallback { callback(Result.failure(e)) }
            }
        }.start()
    }
}
