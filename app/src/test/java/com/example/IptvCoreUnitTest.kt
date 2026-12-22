package com.example

import android.content.Context
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.UrlValidator
import com.example.core.database.EpgSourceEntity
import com.example.core.database.PlaylistEntity
import com.example.core.datastore.OrientationMode
import com.example.core.datastore.UserPreferences
import com.example.core.network.BackupManager
import com.example.core.network.M3uParser
import com.example.core.network.NetworkMonitor
import com.example.core.network.StalkerPortalClient
import com.example.core.network.XmltvParser
import com.example.core.network.XtreamCodesClient
import com.example.core.security.PasswordCrypto
import com.example.domain.model.ContentType
import com.example.domain.model.DrmScheme
import com.example.ui.theme.KurdishFontOption
import com.example.ui.theme.ThemeMode
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IptvCoreUnitTest {

    @Test
    fun `m3u parser handles UTF-8 BOM Kurdish names DRM metadata duplicates and VOD`() {
        val sample = """
            #EXTM3U
            #EXTINF:-1 tvg-id="kurd.news" tvg-logo="https://example.com/logo.png" group-title="کوردی هەواڵ",کەناڵی هەواڵ ڕاستەوخۆ
            #EXTVLCOPT:http-user-agent=CustomUA/1.0
            #KODIPROP:inputstream.adaptive.license_type=com.widevine.alpha
            #KODIPROP:inputstream.adaptive.license_key=https://license.example.com/wv|Authorization=BearerABC
            https://stream.example.com/live/news.m3u8
            # Duplicate URL should be ignored
            #EXTINF:-1 group-title="Dup",Duplicate
            https://stream.example.com/live/news.m3u8
            #EXTINF:-1 group-title="فیلم",فیلمی کوردی
            https://stream.example.com/movie/film1.mp4
            # Malformed entry should be skipped safely
            not-a-valid-url
        """.trimIndent()

        val channels = M3uParser.parse("\uFEFF$sample")
        assertEquals(2, channels.size)
        assertEquals("کەناڵی هەواڵ ڕاستەوخۆ", channels[0].name)
        assertEquals("کوردی هەواڵ", channels[0].groupTitle)
        assertEquals(ContentType.LIVE, channels[0].contentType)
        assertEquals("CustomUA/1.0", channels[0].userAgent)
        assertEquals(DrmScheme.WIDEVINE, channels[0].drmScheme)
        assertEquals("https://license.example.com/wv", channels[0].drmLicenseUrl)
        assertEquals("BearerABC", channels[0].drmHeaders["Authorization"])
        assertEquals(ContentType.VOD, channels[1].contentType)

        // Export round-trip
        val exported = M3uParser.exportToM3u(channels)
        assertTrue(exported.startsWith("#EXTM3U"))
        assertTrue(exported.contains("کەناڵی هەواڵ ڕاستەوخۆ"))
    }

    @Test
    fun `url validator and redactor work safely`() {
        assertTrue(UrlValidator.isValidHttpUrl("https://example.com/list.m3u8"))
        assertTrue(UrlValidator.isValidHttpUrl("http://192.168.1.10:8080/get.php?user=a&pass=b"))
        assertFalse(UrlValidator.isValidHttpUrl("ftp://example.com/file"))
        assertFalse(UrlValidator.isValidHttpUrl("javascript:alert(1)"))
        val redacted = UrlValidator.redactUrlForDisplay("https://example.com/get.php?username=secret&password=123")
        assertFalse(redacted.contains("secret"))
        assertFalse(redacted.contains("123"))
        assertTrue(redacted.contains("example.com"))
    }

    @Test
    fun `xtream parser parses auth categories and streams`() {
        val client = XtreamCodesClient(OkHttpClient())
        val auth = client.parseAuthResponse("""{"user_info":{"auth":1,"status":"Active","message":"OK"}}""")
        assertTrue(auth.authenticated)
        assertEquals("Active", auth.status)

        val cats = client.parseCategoryMap("""[{"category_id":"10","category_name":"Kurdish Live"}]""")
        assertEquals("Kurdish Live", cats["10"])

        val streams = client.parseStreamsArray(
            json = """[{"stream_id":42,"name":"Test Live","category_id":"10","epg_channel_id":"test.id","stream_icon":"https://img.example/a.png"}]""",
            base = "https://panel.example.com",
            username = "u",
            password = "p",
            categories = cats,
            contentType = ContentType.LIVE,
        )
        assertEquals(1, streams.size)
        assertEquals("Kurdish Live", streams[0].groupTitle)
        assertEquals("https://panel.example.com/live/u/p/42.m3u8", streams[0].streamUrl)
    }

    @Test
    fun `xmltv parser parses channels programs and timezone offsets`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <tv>
              <channel id="ch1">
                <display-name>Kurdish TV</display-name>
              </channel>
              <programme start="20261221120000 +0300" stop="20261221130000 +0300" channel="ch1">
                <title>هەواڵەکان</title>
                <desc>پوختەی هەواڵەکانی ئەمڕۆ</desc>
                <category>News</category>
              </programme>
            </tv>
        """.trimIndent()

        val parsed = XmltvParser.parse(xml)
        assertEquals("Kurdish TV", parsed.channelNames["ch1"])
        assertEquals(1, parsed.programs.size)
        assertEquals("هەواڵەکان", parsed.programs[0].title)
        assertEquals("پوختەی هەواڵەکانی ئەمڕۆ", parsed.programs[0].description)
        assertEquals(3_600_000L, parsed.programs[0].endTimeMs - parsed.programs[0].startTimeMs)
    }

    @Test
    fun `backup export never leaks plaintext password and decrypts with valid key`() {
        val playlists = listOf(
            PlaylistEntity(
                id = 7L,
                name = "Authorized Source",
                sourceType = "XTREAM",
                sourceUrl = "https://panel.example.com",
                username = "demoUser",
                encryptedPassword = "superSecretPassword",
            ),
        )
        val epg = listOf(EpgSourceEntity(name = "Guide", sourceType = "XMLTV_URL", sourceUrl = "https://epg.example.com/g.xml"))
        val plainExport = BackupManager.exportJson(
            playlists = playlists,
            favoriteUrls = listOf("https://stream.example.com/live/1.m3u8"),
            hiddenGroups = listOf("Adult"),
            epgSources = epg,
            history = emptyList(),
            preferences = UserPreferences(),
            includeHistory = false,
            encryptionPassword = null,
        )
        assertFalse(plainExport.contains("superSecretPassword"))

        val encExport = BackupManager.exportJson(
            playlists = playlists,
            favoriteUrls = listOf("https://stream.example.com/live/1.m3u8"),
            hiddenGroups = listOf("Adult"),
            epgSources = epg,
            history = emptyList(),
            preferences = UserPreferences(),
            includeHistory = false,
            encryptionPassword = "BackupPass!23",
        )
        assertFalse(encExport.contains("superSecretPassword"))
        assertTrue(encExport.contains("encryptedCredentials"))

        val restored = BackupManager.parseAndValidate(encExport, "BackupPass!23")
        assertTrue(restored.credentialsIncluded)
        assertEquals(1, restored.playlists.size)
        assertEquals("Adult", restored.hiddenGroups[0])

        try {
            BackupManager.parseAndValidate(encExport, "WrongPass")
            fail("Expected decryption failure with wrong password")
        } catch (_: Exception) {
            // Expected
        }
    }

    @Test
    fun `password crypto round trip works`() {
        val cipher = PasswordCrypto.encryptWithPassword("hello-کوردی-123", "code456789")
        assertFalse(cipher.contains("hello"))
        val plain = PasswordCrypto.decryptWithPassword(cipher, "code456789")
        assertEquals("hello-کوردی-123", plain)
    }

    @Test
    fun `kurdish sorani default strings load properly`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val kuConfig = android.content.res.Configuration(baseContext.resources.configuration).apply {
            setLocale(java.util.Locale.forLanguageTag("ckb"))
        }
        val kuContext = baseContext.createConfigurationContext(kuConfig)
        val channelsKu = kuContext.getString(R.string.nav_channels)
        assertTrue("Expected Kurdish Sorani text, got: $channelsKu", channelsKu.contains("ڵ") || channelsKu.contains("ە"))

        val enConfig = android.content.res.Configuration(baseContext.resources.configuration).apply {
            setLocale(java.util.Locale.forLanguageTag("en"))
        }
        val enContext = baseContext.createConfigurationContext(enConfig)
        assertEquals("Channels", enContext.getString(R.string.nav_channels))
    }

    @Test
    fun `default font option is amiri naskh unicode`() {
        assertEquals(KurdishFontOption.AMIRI_NASKH, UserPreferences().fontOption)
        assertEquals(KurdishFontOption.AMIRI_NASKH, KurdishFontOption.fromKey("unknown"))
        assertEquals(KurdishFontOption.AMIRI_NASKH, KurdishFontOption.fromKey("amiri_naskh"))
        val minimalBackup = """
            {"format":"kurdish_iptv_backup","version":1,"playlists":[],"favorites":[],"hiddenGroups":[],"epgSources":[],"history":[],"preferences":{}}
        """.trimIndent()
        val restored = BackupManager.parseAndValidate(minimalBackup, null)
        assertEquals(KurdishFontOption.AMIRI_NASKH, restored.preferences?.fontOption)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val amiriResources = listOf(R.font.amiri_regular, R.font.amiri_bold)
        amiriResources.forEach { resId ->
            val bytes = context.resources.openRawResource(resId).use { it.readBytes() }
            assertTrue("Expected full Unicode Amiri Naskh font (>300KB), got ${bytes.size} bytes", bytes.size > 300_000)
        }
        val naskhResources = listOf(
            R.font.noto_naskh_arabic,
            R.font.noto_naskh_arabic_medium,
            R.font.noto_naskh_arabic_semibold,
            R.font.noto_naskh_arabic_bold,
        )
        naskhResources.forEach { resId ->
            val bytes = context.resources.openRawResource(resId).use { it.readBytes() }
            assertTrue("Expected full Unicode Naskh font (>100KB), got ${bytes.size} bytes", bytes.size > 100_000)
        }
        val amiriTypeface = ResourcesCompat.getFont(context, R.font.amiri_regular)
        assertTrue("Expected Amiri regular Typeface to load", amiriTypeface != null && amiriTypeface != Typeface.DEFAULT)
        val naskhXmlTypeface = ResourcesCompat.getFont(context, R.font.naskh_unicode_family)
        assertTrue("Expected naskh_unicode_family XML Typeface to load", naskhXmlTypeface != null)
    }

    @Test
    fun `stalker mac portal client validates mac and parses channels and create_link`() {
        assertEquals("00:1A:79:AB:CD:EF", StalkerPortalClient.normalizeMac("001a79abcdef"))
        assertEquals("00:1A:79:12:34:56", StalkerPortalClient.normalizeMac("00-1a-79-12-34-56"))
        assertTrue(StalkerPortalClient.isValidMac("00:1A:79:12:34:56"))
        assertFalse(StalkerPortalClient.isValidMac("00:1A:79:ZZ:34:56"))
        assertFalse(StalkerPortalClient.isValidMac("12345"))

        val endpoints = StalkerPortalClient.buildCandidateEndpoints("http://portal.example.com:8080/c/")
        assertTrue(endpoints.contains("http://portal.example.com:8080/portal.php"))
        assertTrue(endpoints.contains("http://portal.example.com:8080/server/load.php"))

        val client = StalkerPortalClient(OkHttpClient())
        assertEquals("TOKEN123", client.parseToken("""{"js":{"token":"TOKEN123","random":"abc"}}"""))

        val genres = client.parseGenres("""{"js":[{"id":"*","title":"All"},{"id":"5","title":"کوردی"}]}""")
        assertEquals(mapOf("5" to "کوردی"), genres)

        val channels = client.parseLiveChannels(
            jsonBody = """{"js":{"data":[{"id":"101","number":"1","name":"کەناڵی ١","tv_genre_id":"5","cmd":"ffrt http://localhost/ch/101","xmltv_id":"ch.1"}]}}""",
            genres = genres,
        )
        assertEquals(1, channels.size)
        assertEquals("کەناڵی ١", channels[0].name)
        assertEquals("کوردی", channels[0].groupTitle)
        assertTrue(StalkerPortalClient.needsDynamicLink(channels[0].streamUrl))

        val resolved = client.parseCreateLinkUrl("""{"js":{"cmd":"ffrt https://stream.example.com/live/101.m3u8?token=xyz"}}""")
        assertEquals("https://stream.example.com/live/101.m3u8?token=xyz", resolved)
    }

    @Test
    fun `receiver skin defaults orientation app name and real network helpers work`() {
        assertEquals(ThemeMode.RECEIVER, UserPreferences().themeMode)
        assertEquals(ThemeMode.RECEIVER, ThemeMode.fromKey("unknown"))
        assertEquals(ThemeMode.RECEIVER, ThemeMode.fromKey("openatv"))
        assertEquals(OrientationMode.AUTO, UserPreferences().orientationMode)
        assertEquals(OrientationMode.AUTO, OrientationMode.fromKey("unknown"))

        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Kurdish IPTV Player", context.getString(R.string.app_name))

        // Verified resolution badges strictly from real video height
        assertEquals("", NetworkMonitor.verifiedQualityBadge(0))
        assertEquals("SD", NetworkMonitor.verifiedQualityBadge(480))
        assertEquals("HD", NetworkMonitor.verifiedQualityBadge(720))
        assertEquals("FHD", NetworkMonitor.verifiedQualityBadge(1080))
        assertEquals("4K", NetworkMonitor.verifiedQualityBadge(2160))

        // Honest byte-rate and bitrate formatting
        assertEquals("0 KB/s", NetworkMonitor.formatBytesRate(0f))
        assertEquals("320 KB/s", NetworkMonitor.formatBytesRate(320f))
        assertEquals("2.0 MB/s", NetworkMonitor.formatBytesRate(2048f))
        assertEquals("-", NetworkMonitor.formatBitrateKbps(0))
        assertEquals("850 kbps", NetworkMonitor.formatBitrateKbps(850))
        assertEquals("4.50 Mbps", NetworkMonitor.formatBitrateKbps(4500))
    }
}
