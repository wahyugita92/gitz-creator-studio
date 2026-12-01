
package com.gitz.creatorstudio

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

object GeographyApi {

    data class CountryInfo(
        val countryCode: String,
        val views: Long,
        val watchMinutes: Double,
        val averageViewDuration: Double
    )

    fun fetchTopCountries(
        accessToken: String,
        videoId: String? = null,
        callback: (Result<List<CountryInfo>>) -> Unit
    ) {
        Thread {
            var connection: HttpURLConnection? = null

            try {
                val endDate = LocalDate.now()
                val startDate = endDate.minusDays(27)

                val videoFilter = if (!videoId.isNullOrBlank()) {
                    "&filters=video%3D%3D$videoId"
                } else ""

                val urlString =
                    "https://youtubeanalytics.googleapis.com/v2/reports" +
                    "?ids=channel%3D%3DMINE" +
                    "&startDate=$startDate" +
                    "&endDate=$endDate" +
                    "&dimensions=country" +
                    "&metrics=views,estimatedMinutesWatched,averageViewDuration" +
                    "&sort=-views" +
                    "&maxResults=10" +
                    videoFilter

                connection = URL(urlString).openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.connectTimeout = 20000
                connection.readTimeout = 20000
                connection.setRequestProperty(
                    "Authorization",
                    "Bearer $accessToken"
                )

                val status = connection.responseCode

                val response = if (status in 200..299) {
                    connection.inputStream.bufferedReader().use { it.readText() }
                } else {
                    connection.errorStream?.bufferedReader()?.use { it.readText() }
                        ?: "HTTP $status"
                }

                if (status !in 200..299) {
                    throw Exception("Geography API HTTP $status: $response")
                }

                val json = JSONObject(response)
                val rows = json.optJSONArray("rows")
                val countries = mutableListOf<CountryInfo>()

                if (rows != null) {
                    for (i in 0 until rows.length()) {
                        val row = rows.getJSONArray(i)

                        countries.add(
                            CountryInfo(
                                countryCode = row.optString(0, ""),
                                views = row.optDouble(1, 0.0).toLong(),
                                watchMinutes = row.optDouble(2, 0.0),
                                averageViewDuration = row.optDouble(3, 0.0)
                            )
                        )
                    }
                }

                Handler(Looper.getMainLooper()).post {
                    callback(Result.success(countries))
                }

            } catch (e: Exception) {
                Handler(Looper.getMainLooper()).post {
                    callback(Result.failure(e))
                }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }
}
