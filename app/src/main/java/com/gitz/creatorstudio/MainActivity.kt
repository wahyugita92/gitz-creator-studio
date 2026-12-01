
package com.gitz.creatorstudio

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.IntentSenderRequest
import androidx.activity.ComponentActivity
import androidx.activity.IntentSenderRequest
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

    // CONTENT DATA
    private var videoList: List<YouTubeApi.VideoInfo>? = null
    private var isLoadingVideos = false
    private var videoError: String? = null
    private var selectedVideo: YouTubeApi.VideoInfo? = null

    companion object {
        private const val YOUTUBE_READONLY =
            "https://www.googleapis.com/auth/youtube.readonly"

        private const val YOUTUBE_ANALYTICS_READONLY =
            "https://www.googleapis.com/auth/yt-analytics.readonly"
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
                message(
                    "Google tidak mengembalikan data izin. " +
                    "Kode hasil: ${result.resultCode}"
                )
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
            Scope(YOUTUBE_ANALYTICS_READONLY)
        )

        val request = AuthorizationRequest.builder()
            .setRequestedScopes(requestedScopes)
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
                            message(
                                "Gagal membuka izin: ${e.localizedMessage}"
                            )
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

        showPage("Home")
        message("Izin berhasil! Sedang mengambil data channel...")

        loadChannelData(token)
    }

    // YOUTUBE DATA API

    private fun loadChannelData(token: String) {
        isLoadingChannel = true
        channelError = null

        YouTubeApi.fetchMyChannel(token) { result ->

            isLoadingChannel = false

            result.onSuccess { info ->
                channelInfo = info
                channelError = null

                if (currentPage == "Home") {
                    showPage("Home")
                }

                message("Data channel berhasil dimuat!")

            }.onFailure { error ->
                channelInfo = null
                channelError = error.localizedMessage
                    ?: "Gagal mengambil data channel"

                if (currentPage == "Home") {
                    showPage("Home")
                }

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

                if (currentPage == "Content") {
                    showPage("Content")
                }

                message("${videos.size} video berhasil dimuat!")

            }.onFailure { error ->
                videoError = error.localizedMessage
                    ?: "Gagal mengambil daftar video"

                if (currentPage == "Content") {
                    showPage("Content")
                }

                message("Gagal mengambil video: $videoError")
            }
        }
    }

    // VIDEO DETAIL

    private fun openVideoDetail(video: YouTubeApi.VideoInfo) {
        selectedVideo = video
        showPage("VideoDetail")
    }

    private fun showVideoDetail() {
        val video = selectedVideo

        if (video == null) {
            pageHeader("Detail Video", "Informasi video")
            content.addView(space(18))
            content.addView(infoPanel("Video tidak ditemukan."))
            return
        }

        pageHeader("Detail Video", "Informasi lengkap konten")

        content.addView(space(18))

        val thumbnail = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(205))
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(panel)
        }

        content.addView(thumbnail)
        loadThumbnail(video.thumbnailUrl, thumbnail)

        content.addView(space(14))

        content.addView(
            text(video.title, 20, white, true)
        )

        content.addView(space(8))

        content.addView(
            text(
                "Video ID: ${video.videoId}",
                11,
                muted,
                false
            )
        )

        content.addView(space(18))

        content.addView(text("Performa video", 18, white, true))
        content.addView(space(10))

        addDetailMetric("Views", formatNumber(video.views))
        addDetailMetric("Likes", formatNumber(video.likes))
        addDetailMetric("Komentar", formatNumber(video.comments))

        content.addView(space(18))

        content.addView(text("Informasi publikasi", 18, white, true))
        content.addView(space(10))

        content.addView(
            infoPanel(
                "Status: ${privacyLabel(video.privacyStatus)}\n\n" +
                "Tanggal publikasi: ${formatPublishedDate(video.publishedAt)}"
            )
        )

        content.addView(space(18))

        content.addView(text("Deskripsi", 18, white, true))
        content.addView(space(8))

        content.addView(
            infoPanel(
                video.description.ifBlank {
                    "Video ini tidak memiliki deskripsi."
                }
            )
        )

        content.addView(space(18))

        val backButton = Button(this).apply {
            text = "Kembali ke daftar video"
            setTextColor(white)
            setBackgroundColor(red)
            setOnClickListener {
                showPage("Content")
            }
        }

        content.addView(
            backButton,
            LinearLayout.LayoutParams(-1, dp(50))
        )
    }

    private fun addDetailMetric(title: String, value: String) {
        content.addView(
            metricCard(title, value, "Data dari YouTube"),
            LinearLayout.LayoutParams(-1, dp(90))
        )
        content.addView(space(8))
    }

    // THUMBNAIL LOADER

    private fun loadThumbnail(
        imageUrl: String,
        imageView: ImageView
    ) {
        if (imageUrl.isBlank()) return

        imageView.tag = imageUrl

        Thread {
            var connection: HttpURLConnection? = null

            try {
                connection = URL(imageUrl)
                    .openConnection() as HttpURLConnection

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
                // Thumbnail gagal dimuat; halaman tetap dapat digunakan.
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    // FORMATTING

    private fun formatNumber(value: String): String {
        val number = value.toLongOrNull() ?: return value

        return NumberFormat.getNumberInstance(
            Locale("id", "ID")
        ).format(number)
    }

    private fun formatHours(minutes: String): String {
        val value = minutes.toDoubleOrNull() ?: return minutes

        val hours = value / 60.0

        return String.format(
            Locale("id", "ID"),
            "%.1f jam",
            hours
        )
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
            val date = value.take(10)
            val parts = date.split("-")

            if (parts.size == 3) {
                "${parts[2]}-${parts[1]}-${parts[0]}"
            } else {
                date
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

    // HOME

    private fun showHome() {
        content.addView(text("GITZ CREATOR STUDIO", 12, red, true))
        content.addView(text("Dashboard", 28, white, true))

        content.addView(
            text("Ringkasan channel YouTube kamu", 14, muted, false)
        )

        content.addView(space(18))

        val login = Button(this).apply {
            text = if (isConnected) {
                "Perbarui izin YouTube"
            } else {
                "Hubungkan channel YouTube"
            }

            setTextColor(white)
            setBackgroundColor(red)

            setOnClickListener {
                connectYouTube()
            }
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
                if (info != null) "Subscriber channel" else "Menunggu data API"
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
                        "Mohon tunggu. Aplikasi sedang mengambil informasi channel kamu."

                    channelError != null ->
                        "Terjadi masalah saat mengambil data. Periksa koneksi internet dan izin akun Google."

                    isConnected ->
                        "Izin sudah diberikan. Tekan Perbarui izin YouTube jika diperlukan."

                    else ->
                        "Belum ada data. Hubungkan channel untuk mulai."
                }
            )
        )

        content.addView(space(20))
        content.addView(text("Gitz Creator Studio • v0.2.0", 12, muted, false))
    }

    // CONTENT

    private fun showContent() {
        pageHeader("Content", "Kelola dan pantau video YouTube kamu")

        content.addView(space(18))

        if (!isConnected || accessToken.isNullOrBlank()) {
            content.addView(
                infoPanel(
                    "Hubungkan akun YouTube melalui halaman Home terlebih dahulu untuk melihat daftar video."
                )
            )
            return
        }

        val refreshButton = Button(this).apply {
            text = when {
                isLoadingVideos -> "Mengambil video..."
                videoList != null -> "Perbarui daftar video"
                else -> "Ambil daftar video"
            }

            isEnabled = !isLoadingVideos
            setTextColor(white)
            setBackgroundColor(red)

            setOnClickListener {
                loadVideos()
            }
        }

        content.addView(
            refreshButton,
            LinearLayout.LayoutParams(-1, dp(50))
        )

        content.addView(space(16))

        if (isLoadingVideos) {
            content.addView(
                infoPanel("Sedang mengambil daftar video dari YouTube. Mohon tunggu...")
            )
            return
        }

        if (videoError != null) {
            content.addView(
                infoPanel(
                    "Gagal mengambil video:\n\n$videoError\n\n" +
                    "Silakan coba lagi."
                )
            )
            return
        }

        val videos = videoList

        if (videos == null) {
            content.addView(
                infoPanel(
                    "Tekan tombol Ambil daftar video untuk menampilkan 20 video terbaru dari channel kamu."
                )
            )
            return
        }

        if (videos.isEmpty()) {
            content.addView(
                infoPanel("Belum ada video yang dapat ditampilkan.")
            )
            return
        }

        content.addView(
            text("${videos.size} video ditemukan", 16, white, true)
        )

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
            setOnClickListener {
                openVideoDetail(video)
            }
        }

        val thumbnail = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(180))
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(bg)
        }

        card.addView(thumbnail)
        loadThumbnail(video.thumbnailUrl, thumbnail)

        card.addView(space(10))

        card.addView(
            text(video.title, 16, white, true)
        )

        card.addView(space(6))

        card.addView(
            text(
                "${formatNumber(video.views)} views  •  " +
                "${formatNumber(video.likes)} likes",
                12,
                muted,
                false
            )
        )

        card.addView(space(5))

        card.addView(
            text(
                "Status: ${privacyLabel(video.privacyStatus)}",
                12,
                green,
                false
            )
        )

        card.addView(space(8))

        card.addView(
            text("Ketuk untuk melihat detail video →", 12, muted, false)
        )

        val params = LinearLayout.LayoutParams(-1, -2)
        params.bottomMargin = dp(14)

        content.addView(card, params)
    }

    // ANALYTICS

    private fun showAnalytics() {
        pageHeader(
            "Analytics",
            "Statistik performa channel • 28 hari terakhir"
        )

        content.addView(space(18))

        val refreshButton = Button(this).apply {
            text = when {
                isLoadingAnalytics -> "Mengambil data..."
                analyticsInfo != null -> "Perbarui Analytics"
                else -> "Ambil Data Analytics"
            }

            isEnabled = !isLoadingAnalytics
            setTextColor(white)
            setBackgroundColor(red)

            setOnClickListener {
                loadAnalyticsData()
            }
        }

        content.addView(
            refreshButton,
            LinearLayout.LayoutParams(-1, dp(50))
        )

        content.addView(space(16))

        if (!isConnected || accessToken.isNullOrBlank()) {
            content.addView(
                infoPanel(
                    "Hubungkan akun YouTube melalui halaman Home terlebih dahulu untuk mengambil data Analytics."
                )
            )
            return
        }

        if (isLoadingAnalytics) {
            content.addView(
                infoPanel(
                    "Sedang mengambil laporan Analytics dari YouTube. Mohon tunggu..."
                )
            )
            return
        }

        if (analyticsError != null) {
            content.addView(
                infoPanel(
                    "Gagal mengambil data Analytics:\n\n$analyticsError\n\n" +
                    "Periksa izin akun dan koneksi internet, lalu coba lagi."
                )
            )
            return
        }

        val info = analyticsInfo

        if (info == null) {
            content.addView(
                infoPanel(
                    "Tekan tombol Ambil Data Analytics untuk mengambil laporan channel selama 28 hari terakhir."
                )
            )
            return
        }

        content.addView(
            metricCard(
                "Views",
                formatNumber(info.views),
                "Penayangan dalam 28 hari"
            ),
            LinearLayout.LayoutParams(-1, dp(105))
        )

        content.addView(space(10))

        content.addView(
            metricCard(
                "Watch time",
                formatHours(info.watchMinutes),
                "Total waktu tonton"
            ),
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

        content.addView(space(18))

        content.addView(
            infoPanel(
                "Laporan diambil langsung dari YouTube Analytics API. " +
                "Periode: 28 hari terakhir. Data dapat mengalami keterlambatan pembaruan dari YouTube."
            )
        )
    }

    // COMMENTS

    private fun showComments() {
        pageHeader("Comments", "Kelola komentar penonton")

        content.addView(space(18))

        content.addView(
            infoPanel(
                "Belum ada komentar yang ditampilkan."
            )
        )

        content.addView(space(12))

        content.addView(
            actionCard(
                "Semua komentar",
                "Melihat komentar dari seluruh video"
            )
        )

        content.addView(
            actionCard(
                "Belum dibalas",
                "Menemukan komentar yang membutuhkan balasan"
            )
        )
    }

    // ANALYTICS DATA

    private fun loadAnalyticsData() {
        val token = accessToken

        if (token.isNullOrBlank()) {
            message("Hubungkan akun YouTube terlebih dahulu.")
            return
        }

        isLoadingAnalytics = true
        analyticsError = null

        showPage("Analytics")
        message("Sedang mengambil data Analytics...")

        YouTubeApi.fetchAnalytics(token) { result ->

            isLoadingAnalytics = false

            result.onSuccess { info ->
                analyticsInfo = info
                analyticsError = null

                if (currentPage == "Analytics") {
                    showPage("Analytics")
                }

                message("Data Analytics berhasil dimuat!")

            }.onFailure { error ->
                analyticsInfo = null
                analyticsError = error.localizedMessage
                    ?: "Gagal mengambil data Analytics"

                if (currentPage == "Analytics") {
                    showPage("Analytics")
                }

                message("Analytics gagal: $analyticsError")
            }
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
                text(value, 25, white, true).apply {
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
            setPadding(dp(18), dp(28), dp(18), dp(28))
            setBackgroundColor(panel)
        }
    }

    private fun actionCard(
        title: String,
        subtitle: String
    ): View {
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

    private fun bottomNav(): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setBackgroundColor(panel)

            listOf("Home", "Content", "Analytics", "Comments")
                .forEach { label ->

                    val button = Button(this@MainActivity).apply {
                        text = label
                        textSize = 10f
                        isAllCaps = false

                        setTextColor(
                            if (currentPage == label) red else muted
                        )

                        setBackgroundColor(Color.TRANSPARENT)

                        isEnabled = currentPage != "VideoDetail"

                        setOnClickListener {
                            showPage(label)
                        }
                    }

                    addView(
                        button,
                        LinearLayout.LayoutParams(0, -1, 1f)
                    )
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

            if (bold) {
                setTypeface(typeface, Typeface.BOLD)
            }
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
