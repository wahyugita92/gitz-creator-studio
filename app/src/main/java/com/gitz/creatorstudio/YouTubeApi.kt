
package com.gitz.creatorstudio

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeFormatter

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

    fun fetchMyChannel(
        accessToken: String,
        callback: (Result<ChannelInfo>) -> Unit
    ) {
        Thread {
            var connection: HttpURLConnection? = null

            try {
                val url = URL(
                    "https://www.googleapis.com/youtube/v3/channels" +
                    "?part=snippet,statistics&mine=true"
                )

                connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                connection.setRequestProperty(
                    "Authorization",
                    "Bearer $accessToken"
                )

                val status = connection.responseCode

                val response = if (status in 200..299) {
                    connection.inputStream.bufferedReader().use {
                        it.readText()
                    }
                } else {
                    connection.errorStream?.bufferedReader()?.use {
                        it.readText()
                    } ?: "HTTP $status"
                }

                if (status !in 200..299) {
                    throw Exception("YouTube API HTTP $status: $response")
                }

                val json = JSONObject(response)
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
                    ) {
                        "Disembunyikan"
                    } else {
                        statistics.optString("subscriberCount", "0")
                    },
                    views = statistics.optString("viewCount", "0"),
                    videos = statistics.optString("videoCount", "0")
                )

                Handler(Looper.getMainLooper()).post {
                    callback(Result.success(info))
                }

            } catch (e: Exception) {
                Handler(Looper.getMainLooper()).post {
                    callback(
                        Result.failure(
                            Exception(
                                e.localizedMessage ?: "Gagal mengambil data channel"
                            )
                        )
                    )
                }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    fun fetchAnalytics(
        accessToken: String,
        callback: (Result<AnalyticsInfo>) -> Unit
    ) {
        Thread {
            var connection: HttpURLConnection? = null

            try {
                val endDate = LocalDate.now()
                val startDate = endDate.minusDays(27)
                val formatter = DateTimeFormatter.ISO_LOCAL_DATE

                val urlString =
                    "https://youtubeanalytics.googleapis.com/v2/reports" +
                    "?ids=channel%3D%3DMINE" +
                    "&startDate=${startDate.format(formatter)}" +
                    "&endDate=${endDate.format(formatter)}" +
                    "&metrics=views,estimatedMinutesWatched,averageViewDuration,subscribersGained"

                connection = URL(urlString).openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                connection.setRequestProperty(
                    "Authorization",
                    "Bearer $accessToken"
                )

                val status = connection.responseCode

                val response = if (status in 200..299) {
                    connection.inputStream.bufferedReader().use {
                        it.readText()
                    }
                } else {
                    connection.errorStream?.bufferedReader()?.use {
                        it.readText()
                    } ?: "HTTP $status"
                }

                if (status !in 200..299) {
                    throw Exception("YouTube Analytics API HTTP $status: $response")
                }

                val json = JSONObject(response)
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

                Handler(Looper.getMainLooper()).post {
                    callback(Result.success(info))
                }

            } catch (e: Exception) {
                Handler(Looper.getMainLooper()).post {
                    callback(
                        Result.failure(
                            Exception(
                                e.localizedMessage
                                    ?: "Gagal mengambil data Analytics"
                            )
                        )
                    )
                }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    fun fetchMyVideos(
        accessToken: String,
        callback: (Result<List<VideoInfo>>) -> Unit
    ) {
        Thread {
            try {
                fun requestJson(urlString: String): JSONObject {
                    val connection =
                        URL(urlString).openConnection() as HttpURLConnection

                    try {
                        connection.requestMethod = "GET"
                        connection.connectTimeout = 15000
                        connection.readTimeout = 15000
                        connection.setRequestProperty(
                            "Authorization",
                            "Bearer $accessToken"
                        )

                        val status = connection.responseCode

                        val response = if (status in 200..299) {
                            connection.inputStream.bufferedReader().use {
                                it.readText()
                            }
                        } else {
                            connection.errorStream?.bufferedReader()?.use {
                                it.readText()
                            } ?: "HTTP $status"
                        }

                        if (status !in 200..299) {
                            throw Exception(
                                "YouTube API HTTP $status: $response"
                            )
                        }

                        return JSONObject(response)
                    } finally {
                        connection.disconnect()
                    }
                }

                // Ambil uploads playlist channel
                val channelJson = requestJson(
                    "https://www.googleapis.com/youtube/v3/channels" +
                    "?part=contentDetails&mine=true"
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

                // Ambil 20 video terbaru
                val playlistJson = requestJson(
                    "https://www.googleapis.com/youtube/v3/playlistItems" +
                    "?part=snippet,contentDetails" +
                    "&playlistId=$uploadsPlaylistId" +
                    "&maxResults=20"
                )

                val playlistItems = playlistJson.optJSONArray("items")
                val videoIds = mutableListOf<String>()

                if (playlistItems != null) {
                    for (i in 0 until playlistItems.length()) {
                        val item = playlistItems.getJSONObject(i)
                        val videoId = item
                            .getJSONObject("contentDetails")
                            .optString("videoId")

                        if (videoId.isNotBlank()) {
                            videoIds.add(videoId)
                        }
                    }
                }

                if (videoIds.isEmpty()) {
                    Handler(Looper.getMainLooper()).post {
                        callback(Result.success(emptyList()))
                    }
                    return@Thread
                }

                // Ambil detail dan statistik video
                val ids = videoIds.joinToString(",")

                val videosJson = requestJson(
                    "https://www.googleapis.com/youtube/v3/videos" +
                    "?part=snippet,statistics,status" +
                    "&id=$ids"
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
                            ?.takeIf { !it.isNullOrBlank() }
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

                Handler(Looper.getMainLooper()).post {
                    callback(Result.success(videos))
                }

            } catch (e: Exception) {
                Handler(Looper.getMainLooper()).post {
                    callback(
                        Result.failure(
                            Exception(
                                e.localizedMessage
                                    ?: "Gagal mengambil daftar video"
                            )
                        )
                    )
                }
            }
        }.start()
    }
}
