
package com.gitz.creatorstudio

import android.os.Bundle
import android.app.AlertDialog
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import android.os.Handler
import android.os.Looper
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

import androidx.activity.ComponentActivity
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts

import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope

import java.net.HttpURLConnection
import java.net.URL
import java.text.NumberFormat
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val bg = Color.rgb(16, 19, 24)
    private val panel = Color.rgb(29, 35, 43)
    private val muted = Color.rgb(164, 174, 187)
    private val white = Color.WHITE
    private val red = Color.rgb(229, 57, 53)
    private val green = Color.rgb(76, 175, 80)
    private val blue = Color.rgb(50, 150, 230)

    private var currentPage = "Home"
    private lateinit var content: LinearLayout

    private var accessToken: String? = null
    private var isConnected = false

    private var isLoadingChannel = false
    private var channelInfo: YouTubeApi.ChannelInfo? = null
    private var channelError: String? = null

    private var isLoadingAnalytics = false
    private var analyticsInfo: YouTubeApi.AnalyticsInfo? = null
    private var analyticsError: String? = null

    private var videoList: List<YouTubeApi.VideoInfo>? = null
    private var isLoadingVideos = false
    private var videoError: String? = null
    private var selectedVideo: YouTubeApi.VideoInfo? = null

    private var countries: List<GeographyApi.CountryInfo>? = null
    private var countryLoading = false
    private var countryError: String? = null

    private var videoCountries: List<GeographyApi.CountryInfo>? = null
    private var videoCountryLoading = false
    private var videoCountryError: String? = null

    private var retention: List<YouTubeApi.RetentionPoint>? = null
    private var retentionLoading = false
    private var retentionError: String? = null

    private var bestDays: List<YouTubeApi.BestUploadDay>? = null
    private var bestDaysLoading = false
    private var bestDaysError: String? = null

    private var metadataSaving = false

    companion object {
        private const val YOUTUBE_READONLY =
            "https://www.googleapis.com/auth/youtube.readonly"

        private const val YOUTUBE_ANALYTICS_READONLY =
            "https://www.googleapis.com/auth/yt-analytics.readonly"

        private const val YOUTUBE_WRITE =
            "https://www.googleapis.com/auth/youtube"
    }

    private val authorizationLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartIntentSenderForResult()
        ) { result ->

            val data = result.data

            if (data != null) {
                try {
                    val authorizationResult =
                        Identity.getAuthorizationClient(this)
                            .getAuthorizationResultFromIntent(data)

                    handleAuthorization(authorizationResult.accessToken)

                } catch (e: Exception) {
                    message(
                        "Gagal membaca hasil Google: " +
                            (e.localizedMessage ?: "Kesalahan tidak diketahui")
                    )
                }
            } else {
                message("Google tidak mengembalikan data izin.")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showPage(currentPage)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun baseLayout(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(18), dp(20), dp(18), dp(12))
        }
    }

    private fun showPage(page: String) {
        currentPage = page

        val root = baseLayout()
        val scroll = ScrollView(this)

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        when (page) {
            "Home" -> showHome()
            "Content" -> showContent()
            "VideoDetail" -> showVideoDetail()
            "Analytics" -> showAnalytics()
            "Comments" -> showComments()
        }

        root.addView(
            bottomNav(),
            LinearLayout.LayoutParams(-1, dp(58))
        )

        setContentView(root)
    }

    // GOOGLE AUTHORIZATION

    private fun connectYouTube() {
        val requestedScopes = listOf(
            Scope(YOUTUBE_READONLY),
            Scope(YOUTUBE_ANALYTICS_READONLY),
            Scope(YOUTUBE_WRITE)
        )

        val request = AuthorizationRequest.builder()
    .setRequestedScopes(requestedScopes)
    .setPrompt(AuthorizationRequest.Prompt.SELECT_ACCOUNT)
    .build()

        Identity.getAuthorizationClient(this)
            .authorize(request)
            .addOnSuccessListener { result ->

                if (result.hasResolution()) {
                    val pendingIntent = result.pendingIntent

                    if (pendingIntent != null) {
                        try {
                            val intentRequest =
                                IntentSenderRequest.Builder(
                                    pendingIntent.intentSender
                                ).build()

                            authorizationLauncher.launch(intentRequest)

                        } catch (e: Exception) {
                            message("Gagal membuka izin: ${e.localizedMessage}")
                        }
                    } else {
                        message("Permintaan izin Google tidak tersedia.")
                    }

                } else {
                    handleAuthorization(result.accessToken)
                }
            }
            .addOnFailureListener { error ->
                message(
                    "Gagal meminta izin Google: " +
                        (error.localizedMessage ?: "Kesalahan tidak diketahui")
                )
            }
    }

    private fun handleAuthorization(token: String?) {
        if (token.isNullOrBlank()) {
            message("Token akses tidak ditemukan. Silakan coba lagi.")
            return
        }

        accessToken = token
        isConnected = true

        channelInfo = null
        channelError = null
        isLoadingChannel = true

        analyticsInfo = null
        analyticsError = null
        isLoadingAnalytics = false

        videoList = null
        videoError = null
        isLoadingVideos = false
        selectedVideo = null

        countries = null
        bestDays = null

        showPage("Home")
        message("Izin Google berhasil diberikan!")
        loadChannelData(token)
    }

    // LOGOUT

private fun confirmLogout() {
    AlertDialog.Builder(this)
        .setTitle("Logout dari YouTube?")
        .setMessage("Sesi aplikasi dan data channel akan dibersihkan.")
        .setNegativeButton("Batal", null)
        .setPositiveButton("Logout") { _, _ ->
            performLogout()
        }
        .show()
}

private fun performLogout() {
    val oldToken = accessToken

    accessToken = null
    isConnected = false

    channelInfo = null
    channelError = null
    isLoadingChannel = false

    analyticsInfo = null
    analyticsError = null
    isLoadingAnalytics = false

    videoList = null
    videoError = null
    isLoadingVideos = false
    selectedVideo = null

    countries = null
    countryError = null
    countryLoading = false

    videoCountries = null
    videoCountryError = null
    videoCountryLoading = false

    retention = null
    retentionError = null
    retentionLoading = false

    bestDays = null
    bestDaysError = null
    bestDaysLoading = false

    metadataSaving = false

    showPage("Home")

    if (!oldToken.isNullOrBlank()) {
        Identity.getAuthorizationClient(this)
            .clearToken(
                ClearTokenRequest.builder()
                    .setToken(oldToken)
                    .build()
            )
    }

    message("Berhasil logout dari Gitz Creator Studio.")
}

    private fun loadChannelData(token: String) {
        isLoadingChannel = true
        channelError = null

        YouTubeApi.fetchMyChannel(token) { result ->
            isLoadingChannel = false

            result.onSuccess { info ->
                channelInfo = info
                channelError = null

                if (currentPage == "Home") showPage("Home")
                message("Data channel berhasil dimuat!")

            }.onFailure { error ->
                channelInfo = null
                channelError = error.localizedMessage
                    ?: "Gagal mengambil data channel"

                if (currentPage == "Home") showPage("Home")
                message("Gagal mengambil data: $channelError")
            }
        }
    }

    // VIDEO LIST

    private fun loadVideos() {
        val token = accessToken

        if (token.isNullOrBlank()) {
            message("Hubungkan akun YouTube terlebih dahulu.")
            return
        }

        if (isLoadingVideos) return

        isLoadingVideos = true
        videoError = null
        showPage("Content")

        YouTubeApi.fetchMyVideos(token) { result ->
            isLoadingVideos = false

            result.onSuccess { videos ->
                videoList = videos
                videoError = null

                if (currentPage == "Content") showPage("Content")
                message("${videos.size} video berhasil dimuat!")

            }.onFailure { error ->
                videoError = error.localizedMessage
                    ?: "Gagal mengambil daftar video"

                if (currentPage == "Content") showPage("Content")
                message("Gagal mengambil video: $videoError")
            }
        }
    }

    // VIDEO DETAIL

    private fun openVideoDetail(video: YouTubeApi.VideoInfo) {
        selectedVideo = video

        retention = null
        retentionError = null
        retentionLoading = false

        videoCountries = null
        videoCountryError = null
        videoCountryLoading = false

        showPage("VideoDetail")
    }

    private fun showVideoDetail() {
        val video = selectedVideo

        if (video == null) {
            pageHeader("Detail Video", "Informasi video")
            content.addView(infoPanel("Video tidak ditemukan."))
            return
        }

        pageHeader("Detail Video", "Performa dan pengelolaan video")
        content.addView(space(16))

        val thumbnail = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(205))
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(panel)
        }

        content.addView(thumbnail)
        loadThumbnail(video.thumbnailUrl, thumbnail)

        content.addView(space(14))
        content.addView(text(video.title, 20, white, true))
        content.addView(space(8))

        content.addView(
            text("Video ID: ${video.videoId}", 11, muted, false)
        )

        content.addView(space(18))
        content.addView(text("Performa video", 18, white, true))
        content.addView(space(10))

        addDetailMetric("Views", formatNumber(video.views))
        addDetailMetric("Likes", formatNumber(video.likes))
        addDetailMetric("Komentar", formatNumber(video.comments))

        content.addView(space(12))
        content.addView(text("Informasi publikasi", 18, white, true))
        content.addView(space(10))

        content.addView(
            infoPanel(
                "Status: ${privacyLabel(video.privacyStatus)}\n\n" +
                    "Tanggal publikasi: ${formatPublishedDate(video.publishedAt)}"
            )
        )

        // EDITOR VIDEO

        content.addView(space(22))
        content.addView(text("Edit informasi video", 19, white, true))
        content.addView(space(6))

        content.addView(
            text(
                "Ubah judul, deskripsi, hashtag, dan tag metadata video.",
                12,
                muted,
                false
            )
        )

        content.addView(space(12))

        content.addView(text("Judul video", 13, muted, true))
        val titleInput = editField("Masukkan judul video")
        titleInput.setText(video.title)
        content.addView(titleInput)

        content.addView(space(10))
        content.addView(text("Deskripsi / caption", 13, muted, true))
        val descriptionInput = editField("Masukkan deskripsi video", multiline = true)
        descriptionInput.setText(video.description)
        content.addView(descriptionInput)

        content.addView(space(10))
        content.addView(text("Tag metadata", 13, muted, true))
        val tagsInput = editField("Contoh: tutorial, editing, creator")
        content.addView(tagsInput)

        content.addView(space(6))
        content.addView(
            text(
                "Pisahkan tag dengan koma. Hashtag seperti #youtube atau #creator ditulis di dalam deskripsi.",
                11,
                muted,
                false
            )
        )

        content.addView(space(12))

        val saveButton = Button(this).apply {
            text = if (metadataSaving) "Menyimpan..." else "Simpan perubahan video"
            isEnabled = !metadataSaving
            setTextColor(white)
            setBackgroundColor(green)

            setOnClickListener {
                saveVideoMetadata(
                    video,
                    titleInput.text.toString(),
                    descriptionInput.text.toString(),
                    tagsInput.text.toString()
                )
            }
        }

        content.addView(saveButton, LinearLayout.LayoutParams(-1, dp(50)))

        // RETENTION

        content.addView(space(24))
        content.addView(text("Audience Retention", 19, white, true))
        content.addView(space(6))

        content.addView(
            text(
                "Grafik persentase penonton yang bertahan sepanjang video.",
                12,
                muted,
                false
            )
        )

        content.addView(space(10))

        content.addView(
            actionButton(
                if (retentionLoading) "Mengambil retention..." else "Muat Audience Retention",
                !retentionLoading
            ) {
                loadVideoRetention(video.videoId)
            }
        )

        content.addView(space(10))

        when {
            retentionLoading ->
                content.addView(infoPanel("Mengambil data retention video..."))

            retentionError != null ->
                content.addView(infoPanel("Retention gagal dimuat:\n$retentionError"))

            retention != null && retention!!.isEmpty() ->
                content.addView(infoPanel("Belum ada data retention untuk video ini."))

            retention != null -> {
                content.addView(
                    RetentionChartView(retention!!).apply {
                        layoutParams = LinearLayout.LayoutParams(-1, dp(220))
                    }
                )
                content.addView(space(8))
                content.addView(
                    infoPanel("Grafik menggunakan data audienceWatchRatio dari YouTube Analytics.")
                )
            }

            else ->
                content.addView(infoPanel("Tekan tombol untuk mengambil grafik retention."))
        }

        // GEOGRAPHY PER VIDEO

        content.addView(space(24))
        content.addView(text("Geography video", 19, white, true))
        content.addView(space(6))

        content.addView(
            text(
                "Negara dengan jumlah penayangan tertinggi pada video ini.",
                12,
                muted,
                false
            )
        )

        content.addView(space(10))

        content.addView(
            actionButton(
                if (videoCountryLoading) "Mengambil data negara..." else "Muat Geography Video",
                !videoCountryLoading
            ) {
                loadVideoCountries(video.videoId)
            }
        )

        content.addView(space(10))

        when {
            videoCountryLoading ->
                content.addView(infoPanel("Mengambil data Geography video..."))

            videoCountryError != null ->
                content.addView(infoPanel("Geography gagal dimuat:\n$videoCountryError"))

            videoCountries != null && videoCountries!!.isEmpty() ->
                content.addView(infoPanel("Belum ada data negara untuk video ini."))

            videoCountries != null ->
                showCountryList(videoCountries!!)

            else ->
                content.addView(infoPanel("Tekan tombol untuk melihat negara penonton video ini."))
        }

        content.addView(space(20))

        content.addView(
            actionButton("Kembali ke daftar video") {
                showPage("Content")
            }
        )
    }

    private fun saveVideoMetadata(
        video: YouTubeApi.VideoInfo,
        title: String,
        description: String,
        tagsText: String
    ) {
        val token = accessToken

        if (token.isNullOrBlank()) {
            message("Hubungkan akun YouTube terlebih dahulu.")
            return
        }

        if (title.isBlank()) {
            message("Judul video tidak boleh kosong.")
            return
        }

        if (metadataSaving) return

        metadataSaving = true
        showPage("VideoDetail")

        val tags = tagsText.split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }

        YouTubeApi.updateVideoMetadata(
            token,
            video.videoId,
            title,
            description,
            tags
        ) { result ->

            metadataSaving = false

            result.onSuccess {
                val updated = video.copy(
                    title = title.trim(),
                    description = description
                )

                selectedVideo = updated

                videoList = videoList?.map {
                    if (it.videoId == video.videoId) updated else it
                }

                showPage("VideoDetail")
                message("Perubahan video berhasil disimpan!")

            }.onFailure { error ->
                showPage("VideoDetail")
                message(
                    "Gagal menyimpan: " +
                        (error.localizedMessage ?: "Kesalahan tidak diketahui")
                )
            }
        }
    }

    private fun loadVideoRetention(videoId: String) {
        val token = accessToken ?: return

        if (retentionLoading) return

        retentionLoading = true
        retentionError = null
        showPage("VideoDetail")

        YouTubeApi.fetchVideoRetention(token, videoId) { result ->
            retentionLoading = false

            result.onSuccess {
                retention = it
                retentionError = null
            }.onFailure {
                retention = null
                retentionError = it.localizedMessage ?: "Gagal mengambil retention"
            }

            if (currentPage == "VideoDetail") showPage("VideoDetail")
        }
    }

    private fun loadVideoCountries(videoId: String) {
        val token = accessToken ?: return

        if (videoCountryLoading) return

        videoCountryLoading = true
        videoCountryError = null
        showPage("VideoDetail")

        GeographyApi.fetchTopCountries(token, videoId) { result ->
            videoCountryLoading = false

            result.onSuccess {
                videoCountries = it
                videoCountryError = null
            }.onFailure {
                videoCountries = null
                videoCountryError = it.localizedMessage ?: "Gagal mengambil Geography"
            }

            if (currentPage == "VideoDetail") showPage("VideoDetail")
        }
    }

    private fun addDetailMetric(title: String, value: String) {
        content.addView(
            metricCard(title, value, "Data dari YouTube"),
            LinearLayout.LayoutParams(-1, dp(90))
        )
        content.addView(space(8))
    }

    // THUMBNAIL

    private fun loadThumbnail(imageUrl: String, imageView: ImageView) {
        if (imageUrl.isBlank()) return

        imageView.tag = imageUrl

        Thread {
            var connection: HttpURLConnection? = null

            try {
                connection = URL(imageUrl).openConnection() as HttpURLConnection
                connection.connectTimeout = 10000
                connection.readTimeout = 10000
                connection.doInput = true
                connection.connect()

                val bitmap = connection.inputStream.use {
                    BitmapFactory.decodeStream(it)
                }

                if (bitmap != null) {
                    Handler(Looper.getMainLooper()).post {
                        if (imageView.tag == imageUrl) {
                            imageView.setImageBitmap(bitmap)
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    // ANALYTICS DATA

    private fun loadAnalyticsData() {
        val token = accessToken

        if (token.isNullOrBlank()) {
            message("Hubungkan akun YouTube terlebih dahulu.")
            return
        }

        if (isLoadingAnalytics) return

        isLoadingAnalytics = true
        analyticsError = null
        showPage("Analytics")

        YouTubeApi.fetchAnalytics(token) { result ->
            isLoadingAnalytics = false

            result.onSuccess {
                analyticsInfo = it
                analyticsError = null
            }.onFailure {
                analyticsInfo = null
                analyticsError = it.localizedMessage ?: "Gagal mengambil Analytics"
            }

            if (currentPage == "Analytics") showPage("Analytics")
        }
    }

    private fun loadCountries() {
        val token = accessToken ?: return

        if (countryLoading) return

        countryLoading = true
        countryError = null
        showPage("Analytics")

        GeographyApi.fetchTopCountries(token) { result ->
            countryLoading = false

            result.onSuccess {
                countries = it
                countryError = null
            }.onFailure {
                countries = null
                countryError = it.localizedMessage ?: "Gagal mengambil Geography"
            }

            if (currentPage == "Analytics") showPage("Analytics")
        }
    }

    private fun loadBestDays() {
        val token = accessToken ?: return

        if (bestDaysLoading) return

        bestDaysLoading = true
        bestDaysError = null
        showPage("Analytics")

        YouTubeApi.fetchBestUploadDays(token) { result ->
            bestDaysLoading = false

            result.onSuccess {
                bestDays = it
                bestDaysError = null
            }.onFailure {
                bestDays = null
                bestDaysError = it.localizedMessage ?: "Gagal mengambil rekomendasi hari"
            }

            if (currentPage == "Analytics") showPage("Analytics")
        }
    }

    // HOME

    private fun showHome() {
        content.addView(text("GITZ CREATOR STUDIO", 12, red, true))
        content.addView(text("Dashboard", 28, white, true))
        content.addView(
            text("Ringkasan channel YouTube kamu", 14, muted, false)
        )

        content.addView(space(18))

        val login = Button(this).apply {
            text = if (isConnected) "Perbarui izin YouTube" else "Hubungkan channel YouTube"
            setTextColor(white)
            setBackgroundColor(red)
            setOnClickListener { connectYouTube() }
        }

        content.addView(login, LinearLayout.LayoutParams(-1, dp(50)))
        content.addView(space(10))

        val info = channelInfo

        content.addView(
            text(
                when {
                    info != null -> info.title
                    isLoadingChannel -> "Sedang mengambil data channel..."
                    channelError != null -> "Gagal memuat channel"
                    isConnected -> "Izin diberikan"
                    else -> "Belum terhubung"
                },
                18,
                if (info != null) white else muted,
                true
            )
        )

        content.addView(space(6))

        content.addView(
            text(
                when {
                    info != null -> "Channel YouTube berhasil terhubung"
                    isLoadingChannel -> "Menghubungi YouTube Data API..."
                    channelError != null -> channelError!!
                    isConnected -> "Menunggu data channel"
                    else -> "Hubungkan channel untuk mulai"
                },
                12,
                if (info != null) green else muted,
                false
            )
        )

        content.addView(space(18))

        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        row1.addView(
            metricCard(
                "Subscribers",
                info?.let { formatNumber(it.subscribers) } ?: "—",
                "Subscriber channel"
            ),
            LinearLayout.LayoutParams(0, dp(112), 1f)
        )

        row1.addView(spaceWidth(10))

        row1.addView(
            metricCard(
                "Views",
                info?.let { formatNumber(it.views) } ?: "—",
                "Total penayangan"
            ),
            LinearLayout.LayoutParams(0, dp(112), 1f)
        )

        content.addView(row1)
        content.addView(space(10))

        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        row2.addView(
            metricCard(
                "Video",
                info?.let { formatNumber(it.videos) } ?: "—",
                "Total konten"
            ),
            LinearLayout.LayoutParams(0, dp(112), 1f)
        )

        row2.addView(spaceWidth(10))

        row2.addView(
            metricCard(
                "Status",
                if (info != null) "Aktif" else "—",
                if (info != null) "API terhubung" else "Menunggu"
            ),
            LinearLayout.LayoutParams(0, dp(112), 1f)
        )

        content.addView(row2)
        content.addView(space(20))
        content.addView(text("Aktivitas channel", 18, white, true))
        content.addView(space(8))

        content.addView(
            infoPanel(
                when {
                    info != null ->
                        "Data channel berhasil diambil langsung dari YouTube Data API."
                    isLoadingChannel ->
                        "Aplikasi sedang mengambil informasi channel kamu."
                    channelError != null ->
                        "Terjadi masalah saat mengambil data. Periksa koneksi dan izin Google."
                    isConnected ->
                        "Izin sudah diberikan. Tekan Perbarui izin YouTube jika diperlukan."
                    else ->
                        "Belum ada data. Hubungkan channel untuk mulai."
                }
            )
        )

        content.addView(space(20))
content.addView(text("Gitz Creator Studio • v0.3.0", 12, muted, false))

if (isConnected) {
    content.addView(space(14))
    content.addView(
        actionButton("Logout dari YouTube") {
            confirmLogout()
        }
    )
}
    }

    // CONTENT

    private fun showContent() {
        pageHeader("Content", "Kelola dan pantau video YouTube kamu")
        content.addView(space(18))

        if (!isConnected || accessToken.isNullOrBlank()) {
            content.addView(
                infoPanel("Hubungkan akun YouTube melalui halaman Home terlebih dahulu.")
            )
            return
        }

        content.addView(
            actionButton(
                when {
                    isLoadingVideos -> "Mengambil video..."
                    videoList != null -> "Perbarui daftar video"
                    else -> "Ambil daftar video"
                },
                !isLoadingVideos
            ) {
                loadVideos()
            }
        )

        content.addView(space(16))

        if (isLoadingVideos) {
            content.addView(infoPanel("Sedang mengambil daftar video dari YouTube..."))
            return
        }

        if (videoError != null) {
            content.addView(infoPanel("Gagal mengambil video:\n\n$videoError"))
            return
        }

        val videos = videoList

        if (videos == null) {
            content.addView(
                infoPanel("Tekan tombol Ambil daftar video untuk menampilkan 20 video terbaru.")
            )
            return
        }

        if (videos.isEmpty()) {
            content.addView(infoPanel("Belum ada video yang dapat ditampilkan."))
            return
        }

        content.addView(text("${videos.size} video ditemukan", 16, white, true))
        content.addView(space(12))

        videos.forEach { video ->
            addVideoCard(video)
        }
    }

    private fun addVideoCard(video: YouTubeApi.VideoInfo) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setBackgroundColor(panel)
            isClickable = true
            isFocusable = true
            setOnClickListener { openVideoDetail(video) }
        }

        val thumbnail = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(180))
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(bg)
        }

        card.addView(thumbnail)
        loadThumbnail(video.thumbnailUrl, thumbnail)
        card.addView(space(10))
        card.addView(text(video.title, 16, white, true))
        card.addView(space(6))

        card.addView(
            text(
                "${formatNumber(video.views)} views  •  ${formatNumber(video.likes)} likes",
                12,
                muted,
                false
            )
        )

        card.addView(space(5))
        card.addView(
            text("Status: ${privacyLabel(video.privacyStatus)}", 12, green, false)
        )
        card.addView(space(8))
        card.addView(text("Ketuk untuk melihat detail video →", 12, muted, false))

        val params = LinearLayout.LayoutParams(-1, -2)
        params.bottomMargin = dp(14)
        content.addView(card, params)
    }

    // ANALYTICS

    private fun showAnalytics() {
        pageHeader("Analytics", "Statistik performa channel")
        content.addView(space(18))

        if (!isConnected || accessToken.isNullOrBlank()) {
            content.addView(
                infoPanel("Hubungkan akun YouTube melalui halaman Home terlebih dahulu.")
            )
            return
        }

        content.addView(
            actionButton(
                when {
                    isLoadingAnalytics -> "Mengambil data..."
                    analyticsInfo != null -> "Perbarui Analytics"
                    else -> "Ambil Data Analytics"
                },
                !isLoadingAnalytics
            ) {
                loadAnalyticsData()
            }
        )

        content.addView(space(14))

        if (isLoadingAnalytics) {
            content.addView(infoPanel("Sedang mengambil laporan Analytics..."))
        } else if (analyticsError != null) {
            content.addView(infoPanel("Analytics gagal dimuat:\n$analyticsError"))
        } else {
            val info = analyticsInfo

            if (info == null) {
                content.addView(
                    infoPanel("Tekan Ambil Data Analytics untuk mengambil laporan 28 hari terakhir.")
                )
            } else {
                content.addView(
                    metricCard("Views", formatNumber(info.views), "Penayangan 28 hari"),
                    LinearLayout.LayoutParams(-1, dp(105))
                )
                content.addView(space(10))

                content.addView(
                    metricCard("Watch time", formatHours(info.watchMinutes), "Total waktu tonton"),
                    LinearLayout.LayoutParams(-1, dp(105))
                )
                content.addView(space(10))

                content.addView(
                    metricCard(
                        "Average view duration",
                        formatDuration(info.averageViewDuration),
                        "Rata-rata durasi tontonan"
                    ),
                    LinearLayout.LayoutParams(-1, dp(105))
                )
                content.addView(space(10))

                content.addView(
                    metricCard(
                        "Subscribers gained",
                        formatNumber(info.subscribersGained),
                        "Subscriber yang diperoleh"
                    ),
                    LinearLayout.LayoutParams(-1, dp(105))
                )
            }
        }

        // GEOGRAPHY CHANNEL

        content.addView(space(24))
        content.addView(text("Top countries", 19, white, true))
        content.addView(space(6))
        content.addView(
            text("Negara dengan penayangan terbanyak selama 28 hari terakhir.", 12, muted, false)
        )
        content.addView(space(10))

        content.addView(
            actionButton(
                if (countryLoading) "Mengambil data negara..." else "Muat Geography Channel",
                !countryLoading
            ) {
                loadCountries()
            }
        )

        content.addView(space(10))

        when {
            countryLoading ->
                content.addView(infoPanel("Mengambil data negara penonton..."))

            countryError != null ->
                content.addView(infoPanel("Geography gagal dimuat:\n$countryError"))

            countries != null && countries!!.isEmpty() ->
                content.addView(infoPanel("Belum ada data negara."))

            countries != null ->
                showCountryList(countries!!)

            else ->
                content.addView(infoPanel("Tekan tombol untuk melihat negara penonton channel."))
        }

        // BEST UPLOAD DAYS

        content.addView(space(24))
        content.addView(text("Rekomendasi hari upload", 19, white, true))
        content.addView(space(6))

        content.addView(
            text(
                "Estimasi berdasarkan performa historis channel selama 90 hari. Ini bukan jadwal pasti kapan penonton sedang online.",
                12,
                muted,
                false
            )
        )

        content.addView(space(10))

        content.addView(
            actionButton(
                if (bestDaysLoading) "Menganalisis..." else "Analisis hari terbaik",
                !bestDaysLoading
            ) {
                loadBestDays()
            }
        )

        content.addView(space(10))

        when {
            bestDaysLoading ->
                content.addView(infoPanel("Menganalisis performa berdasarkan hari..."))

            bestDaysError != null ->
                content.addView(infoPanel("Gagal menganalisis hari upload:\n$bestDaysError"))

            bestDays != null && bestDays!!.isEmpty() ->
                content.addView(infoPanel("Belum cukup data untuk membuat rekomendasi."))

            bestDays != null -> {
                bestDays!!.forEachIndexed { index, day ->
                    val label = if (index == 0) " • Performa tertinggi" else ""
                    content.addView(
                        metricCard(
                            "${day.dayName}$label",
                            formatNumber(day.views.toString()),
                            "Views historis • ${formatHours(day.watchMinutes.toString())} ditonton"
                        ),
                        LinearLayout.LayoutParams(-1, dp(100))
                    )
                    content.addView(space(8))
                }
            }

            else ->
                content.addView(infoPanel("Tekan tombol untuk menganalisis hari dengan performa terbaik."))
        }

        content.addView(space(18))
        content.addView(
            infoPanel(
                "Data Analytics berasal dari YouTube Analytics API. Angka dapat mengalami keterlambatan pembaruan."
            )
        )
    }

    private fun showCountryList(list: List<GeographyApi.CountryInfo>) {
        list.forEachIndexed { index, country ->
            val countryName = try {
                Locale("", country.countryCode).displayCountry
                    .ifBlank { country.countryCode }
            } catch (_: Exception) {
                country.countryCode
            }

            content.addView(
                metricCard(
                    "${index + 1}. $countryName (${country.countryCode})",
                    formatNumber(country.views.toString()),
                    "Views • ${formatHours(country.watchMinutes.toString())} ditonton"
                ),
                LinearLayout.LayoutParams(-1, dp(96))
            )
            content.addView(space(8))
        }
    }

    // COMMENTS

    private fun showComments() {
        pageHeader("Comments", "Kelola komentar penonton")
        content.addView(space(18))
        content.addView(infoPanel("Belum ada komentar yang ditampilkan."))
        content.addView(space(12))

        content.addView(actionCard("Semua komentar", "Melihat komentar dari seluruh video"))
        content.addView(actionCard("Belum dibalas", "Menemukan komentar yang membutuhkan balasan"))
    }

    // RETENTION CHART

    private inner class RetentionChartView(
        private val points: List<YouTubeApi.RetentionPoint>
    ) : View(this) {

        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(40, 190, 150)
            strokeWidth = dp(3).toFloat()
            style = Paint.Style.STROKE
        }

        private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(70, 80, 92)
            strokeWidth = dp(1).toFloat()
        }

        private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = dp(10).toFloat()
        }

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(35, 40, 190, 150)
            style = Paint.Style.FILL
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)

            if (points.isEmpty()) return

            val left = dp(35).toFloat()
            val right = width - dp(12).toFloat()
            val top = dp(18).toFloat()
            val bottom = height - dp(28).toFloat()

            for (i in 0..4) {
                val y = top + (bottom - top) * i / 4f
                canvas.drawLine(left, y, right, y, gridPaint)
                canvas.drawText("${100 - i * 25}%", 0f, y + dp(4), labelPaint)
            }

            val path = Path()
            val fillPath = Path()

            points.forEachIndexed { index, point ->
                val x = left + (right - left) *
                    index.toFloat() / (points.size - 1).coerceAtLeast(1)

                val ratio = point.audienceWatchRatio.coerceIn(0.0, 1.5)
                val y = bottom - (ratio / 1.5 * (bottom - top)).toFloat()

                if (index == 0) {
                    path.moveTo(x, y)
                    fillPath.moveTo(x, bottom)
                    fillPath.lineTo(x, y)
                } else {
                    path.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }

            val lastX = right
            fillPath.lineTo(lastX, bottom)
            fillPath.close()

            canvas.drawPath(fillPath, fillPaint)
            canvas.drawPath(path, linePaint)

            canvas.drawText("Awal video", left, height.toFloat() - dp(5), labelPaint)
            canvas.drawText("Akhir video", right - dp(48), height.toFloat() - dp(5), labelPaint)
        }
    }

    // UI HELPERS

    private fun pageHeader(title: String, subtitle: String) {
        content.addView(text("GITZ CREATOR STUDIO", 12, red, true))
        content.addView(space(7))
        content.addView(text(title, 28, white, true))
        content.addView(text(subtitle, 14, muted, false))
    }

    private fun metricCard(
        title: String,
        value: String,
        subtitle: String
    ): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(13), dp(10), dp(10))
            setBackgroundColor(panel)

            addView(text(title, 13, muted, false))

            addView(
                text(value, 23, white, true).apply {
                    setPadding(0, dp(5), 0, dp(1))
                }
            )

            addView(text(subtitle, 11, muted, false))
        }
    }

    private fun infoPanel(message: String): View {
        return TextView(this).apply {
            text = message
            textSize = 14f
            setTextColor(muted)
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(24), dp(18), dp(24))
            setBackgroundColor(panel)
        }
    }

    private fun actionCard(title: String, subtitle: String): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(16), dp(15))
            setBackgroundColor(panel)
            addView(text(title, 16, white, true))
            addView(space(5))
            addView(text(subtitle, 12, muted, false))
        }.also {
            val params = LinearLayout.LayoutParams(-1, -2)
            params.bottomMargin = dp(10)
            it.layoutParams = params
        }
    }

    private fun actionButton(
        label: String,
        enabled: Boolean = true,
        action: () -> Unit
    ): Button {
        return Button(this).apply {
            text = label
            isEnabled = enabled
            setTextColor(white)
            setBackgroundColor(red)
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(-1, dp(50))
        }
    }

    private fun editField(
        hintText: String,
        multiline: Boolean = false
    ): EditText {
        return EditText(this).apply {
            hint = hintText
            textSize = 14f
            setTextColor(white)
            setHintTextColor(muted)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(panel)

            if (multiline) {
                minLines = 5
                gravity = Gravity.TOP
                inputType = android.text.InputType.TYPE_CLASS_TEXT or
                    android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            } else {
                isSingleLine = true
                inputType = android.text.InputType.TYPE_CLASS_TEXT
            }

            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
    }

    private fun bottomNav(): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setBackgroundColor(panel)

            listOf("Home", "Content", "Analytics", "Comments").forEach { label ->

                val button = Button(this@MainActivity).apply {
                    text = label
                    textSize = 10f
                    isAllCaps = false

                    setTextColor(if (currentPage == label) red else muted)
                    setBackgroundColor(Color.TRANSPARENT)
                    isEnabled = currentPage != "VideoDetail"

                    setOnClickListener { showPage(label) }
                }

                addView(button, LinearLayout.LayoutParams(0, -1, 1f))
            }
        }
    }

    private fun text(
        value: String,
        size: Int,
        color: Int,
        bold: Boolean
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)

            if (bold) setTypeface(typeface, Typeface.BOLD)
        }
    }

    private fun space(height: Int): View {
        return View(this).apply {
            layoutParams = LinearLayout.LayoutParams(1, dp(height))
        }
    }

    private fun spaceWidth(width: Int): View {
        return View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(width), 1)
        }
    }

    // FORMATTING

    private fun formatNumber(value: String): String {
        val number = value.toLongOrNull() ?: return value
        return NumberFormat.getNumberInstance(Locale("id", "ID")).format(number)
    }

    private fun formatHours(minutes: String): String {
        val value = minutes.toDoubleOrNull() ?: return minutes
        return String.format(Locale("id", "ID"), "%.1f jam", value / 60.0)
    }

    private fun formatDuration(seconds: String): String {
        val value = seconds.toDoubleOrNull() ?: return seconds
        val totalSeconds = value.toInt()
        val minutes = totalSeconds / 60
        val remainingSeconds = totalSeconds % 60

        return String.format(
            Locale("id", "ID"),
            "%d:%02d",
            minutes,
            remainingSeconds
        )
    }

    private fun formatPublishedDate(value: String): String {
        if (value.isBlank()) return "Tidak tersedia"

        return try {
            val parts = value.take(10).split("-")
            if (parts.size == 3) {
                "${parts[2]}-${parts[1]}-${parts[0]}"
            } else {
                value.take(10)
            }
        } catch (_: Exception) {
            value
        }
    }

    private fun privacyLabel(value: String): String {
        return when (value.lowercase(Locale.ROOT)) {
            "public" -> "Publik"
            "private" -> "Privat"
            "unlisted" -> "Tidak Publik"
            else -> "Tidak diketahui"
        }
    }

    private fun message(value: String) {
        Toast.makeText(this, value, Toast.LENGTH_LONG).show()
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        when (currentPage) {
            "VideoDetail" -> showPage("Content")
            "Content", "Analytics", "Comments" -> showPage("Home")
            else -> super.onBackPressed()
        }
    }
}
