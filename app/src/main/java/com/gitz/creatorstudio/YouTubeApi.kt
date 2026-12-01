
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
                    AnalyticsInfo(
                        views = "0",
                        watchMinutes = "0",
                        averageViewDuration = "0",
                        subscribersGained = "0"
                    )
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
}
