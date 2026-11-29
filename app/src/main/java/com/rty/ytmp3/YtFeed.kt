package com.rty.ytmp3

import android.content.Context
import android.telephony.TelephonyManager
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

data class FeedItem(
    val id: String,
    val title: String,
    val channel: String,
    val duration: String,
    val metaLine: String,
    val thumb: String = "https://i.ytimg.com/vi/$id/hqdefault.jpg"
) {
    fun toSearchItem(): SearchItem = SearchItem(id, title, channel, duration)
}

data class FeedCategory(
    val id: String,
    val label: String,
    val browseId: String? = null,
    val params: String? = null,
    val fallbackQuery: String? = null
)

data class FeedPage(
    val items: List<FeedItem>,
    val continuation: String? = null,
    val countryCode: String = "US"
)

/**
 * Persists YouTube session cookies (VISITOR_INFO1_LIVE, YSC, PREF, etc.) in SharedPreferences
 * so native requests keep watch/browse session state across app restarts without a WebView.
 */
class PrefsCookieJar(ctx: Context) : CookieJar {
    private val prefs = ctx.applicationContext.getSharedPreferences("yt_native_cookies", Context.MODE_PRIVATE)
    private val store = LinkedHashMap<String, Cookie>()

    init {
        loadAll()
    }

    @Synchronized
    private fun loadAll() {
        val now = System.currentTimeMillis()
        val raw = prefs.getString("cookies_json", null) ?: return
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val urlStr = o.optString("url", "")
                val setCookie = o.optString("cookie", "")
                val url = HttpUrl.Builder().scheme("https").host(urlStr.ifBlank { "www.youtube.com" }).build()
                val c = Cookie.parse(url, setCookie) ?: continue
                if (c.expiresAt >= now) {
                    store["${c.domain}|${c.path}|${c.name}"] = c
                }
            }
        } catch (_: Exception) {
        }
    }

    @Synchronized
    private fun persist() {
        val now = System.currentTimeMillis()
        val arr = JSONArray()
        val it = store.entries.iterator()
        while (it.hasNext()) {
            val c = it.next().value
            if (c.expiresAt < now) {
                it.remove()
            } else {
                arr.put(JSONObject().put("url", c.domain).put("cookie", c.toString()))
            }
        }
        prefs.edit().putString("cookies_json", arr.toString()).apply()
    }

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        var changed = false
        for (c in cookies) {
            store["${c.domain}|${c.path}|${c.name}"] = c
            changed = true
        }
        if (changed) persist()
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        val matched = store.values.filter { it.expiresAt >= now && it.matches(url) }.toMutableList()
        if (url.host.endsWith("youtube.com") && matched.none { it.name == "CONSENT" }) {
            Cookie.parse(url, "CONSENT=YES+cb.20250101-00-p0.en+FX+999; Domain=.youtube.com; Path=/")
                ?.let { matched.add(it) }
        }
        return matched
    }

    @Synchronized
    fun clearAll() {
        store.clear()
        prefs.edit().clear().apply()
    }
}

object YtFeed {
    private const val PREFS_NAME = "yt_feed_state"
    private const val KEY_VISITOR = "visitor_data"
    private const val KEY_RECENT_IDS = "recent_ids"
    private const val KEY_RECENT_QUERIES = "recent_queries"
    private const val CLIENT_VERSION = "2.20260201.01.00"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    @Volatile private var cookieJar: PrefsCookieJar? = null
    @Volatile private var httpClient: OkHttpClient? = null

    val CATEGORIES = listOf(
        FeedCategory("for_you", "For You", browseId = "FEwhat_to_watch", fallbackQuery = "trending"),
        FeedCategory("music", "Music", browseId = "UC-9-kyTW8ZkZNDHQJ6FgpwQ", fallbackQuery = "top music hits"),
        FeedCategory("trending", "Trending", browseId = "FEexplore", fallbackQuery = "viral videos"),
        FeedCategory("gaming", "Gaming", browseId = "UCOpNcN46UbXVtpKMrmU4Abg", fallbackQuery = "gaming highlights"),
        FeedCategory("movies", "Movies", browseId = "UClgRkhTL3_hImCAmdLfDE4g", fallbackQuery = "new movie trailers"),
        FeedCategory("news", "News", browseId = "UCYfdidRxbB8Qhf0Nx7ioOYw", fallbackQuery = "breaking news today"),
        FeedCategory("sports", "Sports", browseId = "UCEgdi0XIXXZ-qJOFPf4JSKw", fallbackQuery = "sports highlights")
    )

    fun getCookieJar(ctx: Context): PrefsCookieJar {
        cookieJar?.let { return it }
        synchronized(this) {
            cookieJar?.let { return it }
            return PrefsCookieJar(ctx.applicationContext).also { cookieJar = it }
        }
    }

    private fun client(ctx: Context): OkHttpClient {
        httpClient?.let { return it }
        synchronized(this) {
            httpClient?.let { return it }
            return OkHttpClient.Builder()
                .cookieJar(getCookieJar(ctx))
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .build()
                .also { httpClient = it }
        }
    }

    /** Detects the user's 2-letter country code from cellular network / SIM / device locale (no GPS needed). */
    fun detectCountry(ctx: Context): String {
        try {
            val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            val net = tm?.networkCountryIso?.trim()?.uppercase(Locale.US).orEmpty()
            if (net.length == 2) return net
            val sim = tm?.simCountryIso?.trim()?.uppercase(Locale.US).orEmpty()
            if (sim.length == 2) return sim
        } catch (_: Exception) {
        }
        val loc = Locale.getDefault().country.trim().uppercase(Locale.US)
        return if (loc.length == 2) loc else "US"
    }

    fun detectLanguage(): String {
        val lang = Locale.getDefault().language.trim().lowercase(Locale.US)
        return if (lang.length in 2..3) lang else "en"
    }

    private fun countryDisplayName(code: String): String {
        val name = Locale("", code).getDisplayCountry(Locale.ENGLISH)
        return name.ifBlank { code }
    }

    fun recordWatched(ctx: Context, videoId: String) {
        if (videoId.length != 11) return
        val prefs = ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cur = getRecentIds(ctx).toMutableList()
        cur.remove(videoId)
        cur.add(0, videoId)
        prefs.edit().putString(KEY_RECENT_IDS, cur.take(12).joinToString(",")).apply()
    }

    fun recordSearch(ctx: Context, query: String) {
        val clean = query.trim()
        if (clean.length < 2 || clean.startsWith("http", ignoreCase = true)) return
        val prefs = ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cur = getRecentQueries(ctx).toMutableList()
        cur.removeAll { it.equals(clean, ignoreCase = true) }
        cur.add(0, clean)
        prefs.edit().putString(KEY_RECENT_QUERIES, cur.take(6).joinToString("||")).apply()
    }

    private fun getRecentIds(ctx: Context): List<String> {
        val raw = ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_RECENT_IDS, "") ?: ""
        return raw.split(",").map { it.trim() }.filter { it.length == 11 }
    }

    private fun getRecentQueries(ctx: Context): List<String> {
        val raw = ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_RECENT_QUERIES, "") ?: ""
        return raw.split("||").map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun getVisitorData(ctx: Context): String {
        return ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_VISITOR, "") ?: ""
    }

    private fun saveVisitorData(ctx: Context, visitor: String) {
        if (visitor.isBlank()) return
        ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_VISITOR, visitor).apply()
    }

    fun clearSession(ctx: Context) {
        getCookieJar(ctx).clearAll()
        ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
    }

    /** Seeds YouTube cookies + geo-localized visitorData from the device's IP on first run. */
    private fun ensureVisitorData(ctx: Context, gl: String, hl: String): String {
        val existing = getVisitorData(ctx)
        if (existing.isNotBlank()) return existing
        try {
            val req = Request.Builder()
                .url("https://www.youtube.com/sw.js_data")
                .header("User-Agent", USER_AGENT)
                .header("Accept-Language", "$hl-$gl,$hl;q=0.9")
                .build()
            client(ctx).newCall(req).execute().use { r ->
                val body = r.body?.string() ?: return ""
                val clean = body.removePrefix(")]}'")
                val m = Regex("\"(Cg[a-zA-Z0-9_%-]{10,})\"").find(clean)
                val v = m?.groupValues?.get(1).orEmpty()
                if (v.isNotBlank()) {
                    saveVisitorData(ctx, v)
                    return v
                }
            }
        } catch (_: Exception) {
        }
        return ""
    }

    /** Calls YouTube's native InnerTube /youtubei/v1/browse endpoint using persisted cookies & geo. */
    private fun innerTubeBrowse(
        ctx: Context,
        gl: String,
        hl: String,
        browseId: String?,
        params: String? = null,
        continuation: String? = null
    ): Pair<List<FeedItem>, String?> {
        val visitor = ensureVisitorData(ctx, gl, hl)
        val clientObj = JSONObject()
            .put("clientName", "WEB")
            .put("clientVersion", CLIENT_VERSION)
            .put("hl", hl)
            .put("gl", gl)
        if (visitor.isNotBlank()) clientObj.put("visitorData", visitor)

        val payload = JSONObject().put("context", JSONObject().put("client", clientObj))
        if (!continuation.isNullOrBlank()) {
            payload.put("continuation", continuation)
        } else if (!browseId.isNullOrBlank()) {
            payload.put("browseId", browseId)
            if (!params.isNullOrBlank()) payload.put("params", params)
        }

        val reqBuilder = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/browse?prettyPrint=false")
            .post(payload.toString().toRequestBody(JSON_MEDIA))
            .header("User-Agent", USER_AGENT)
            .header("Accept-Language", "$hl-$gl,$hl;q=0.9")
            .header("Origin", "https://www.youtube.com")
            .header("Referer", "https://www.youtube.com/")
            .header("X-YouTube-Client-Name", "1")
            .header("X-YouTube-Client-Version", CLIENT_VERSION)
        if (visitor.isNotBlank()) reqBuilder.header("X-Goog-Visitor-Id", visitor)

        client(ctx).newCall(reqBuilder.build()).execute().use { r ->
            if (!r.isSuccessful) return emptyList<FeedItem>() to null
            val raw = r.body?.string() ?: return emptyList<FeedItem>() to null
            val root = JSONObject(raw)

            val newVisitor = root.optJSONObject("responseContext")?.optString("visitorData", "").orEmpty()
            if (newVisitor.isNotBlank()) saveVisitorData(ctx, newVisitor)

            val out = mutableListOf<FeedItem>()
            val seen = HashSet<String>()
            val nextToken = arrayOf<String?>(null)
            walkJson(root, out, seen, nextToken)
            return out to nextToken[0]
        }
    }

    /** Loads a geo-targeted & cookie/history-personalized native YouTube feed page. */
    fun loadCategory(
        ctx: Context,
        category: FeedCategory,
        continuation: String? = null
    ): FeedPage {
        val gl = detectCountry(ctx)
        val hl = detectLanguage()

        // Pagination request
        if (!continuation.isNullOrBlank()) {
            val (more, next) = runCatching {
                innerTubeBrowse(ctx, gl, hl, browseId = null, continuation = continuation)
            }.getOrDefault(emptyList<FeedItem>() to null)
            return FeedPage(more, next, gl)
        }

        val merged = mutableListOf<FeedItem>()
        val seen = HashSet<String>()
        var nextToken: String? = null

        fun addUnique(items: List<FeedItem>) {
            for (item in items) {
                if (item.id.length == 11 && seen.add(item.id)) {
                    merged += item
                }
            }
        }

        // 1. Primary InnerTube browse using persisted cookies + visitorData + gl/hl
        if (!category.browseId.isNullOrBlank()) {
            val (items, token) = runCatching {
                innerTubeBrowse(ctx, gl, hl, category.browseId, category.params)
            }.getOrDefault(emptyList<FeedItem>() to null)
            addUnique(items)
            nextToken = token
        }

        // 2. For "For You": blend personalized recommendations from local watch & search history
        if (category.id == "for_you") {
            val recentIds = getRecentIds(ctx)
            for (vid in recentIds.take(2)) {
                val related = runCatching { Yt.resolvePlayback(vid).upNext }.getOrDefault(emptyList())
                val mapped = related.take(10).map { r ->
                    FeedItem(
                        id = r.id,
                        title = r.title,
                        channel = r.channel,
                        duration = r.duration,
                        metaLine = listOf(r.channel, "Recommended for you").filter { it.isNotBlank() }.joinToString(" • ")
                    )
                }
                addUnique(mapped)
            }

            if (merged.size < 12) {
                val recentQ = getRecentQueries(ctx).firstOrNull()
                if (!recentQ.isNullOrBlank()) {
                    val searched = runCatching { Yt.search(recentQ) }.getOrDefault(emptyList())
                    addUnique(searched.take(10).map { toFeedItem(it) })
                }
            }

            // If still sparse on a brand-new cookie, pull regional Explore + Music feed
            if (merged.size < 10) {
                val (expItems, expToken) = runCatching {
                    innerTubeBrowse(ctx, gl, hl, "FEexplore")
                }.getOrDefault(emptyList<FeedItem>() to null)
                addUnique(expItems)
                if (nextToken == null) nextToken = expToken
            }
        }

        // 3. Regional fallback via geo-localized search if YouTube returned an empty guest browse response
        if (merged.size < 6) {
            val country = countryDisplayName(gl)
            val fallbackQ = "${category.fallbackQuery ?: category.label} $country"
            val searched = runCatching { Yt.search(fallbackQ) }.getOrDefault(emptyList())
            addUnique(searched.map { toFeedItem(it) })
        }

        return FeedPage(merged, nextToken, gl)
    }

    /** Loads the next page endlessly: tries InnerTube continuation first, then related videos & regional queries. */
    fun loadMore(
        ctx: Context,
        category: FeedCategory,
        continuation: String?,
        existingIds: Set<String>,
        seedIds: List<String>,
        pageNumber: Int
    ): FeedPage {
        val gl = detectCountry(ctx)
        val hl = detectLanguage()
        val seen = existingIds.toHashSet()
        val added = mutableListOf<FeedItem>()
        var nextToken: String? = null

        fun addUnique(list: List<FeedItem>) {
            for (item in list) {
                if (item.id.length == 11 && seen.add(item.id)) added += item
            }
        }

        // 1. Try YouTube InnerTube continuation token if available
        if (!continuation.isNullOrBlank()) {
            val (more, next) = runCatching {
                innerTubeBrowse(ctx, gl, hl, browseId = null, continuation = continuation)
            }.getOrDefault(emptyList<FeedItem>() to null)
            addUnique(more)
            nextToken = next
        }

        // 2. Fallback: pull related "Up next" videos from items already in the feed
        if (added.size < 6) {
            for (seed in seedIds.take(2)) {
                val related = runCatching { Yt.resolvePlayback(seed).upNext }.getOrDefault(emptyList())
                addUnique(related.map { toFeedItem(it) })
                if (added.size >= 10) break
            }
        }

        // 3. Secondary fallback: rotate regional queries so scrolling never hits a dead end
        if (added.size < 4) {
            val suffixes = listOf("latest", "new", "official", "hits", "popular", "mix", "top", "best")
            val suffix = suffixes[pageNumber % suffixes.size]
            val country = countryDisplayName(gl)
            val q = "${category.fallbackQuery ?: category.label} $suffix $country"
            val searched = runCatching { Yt.search(q) }.getOrDefault(emptyList())
            addUnique(searched.map { toFeedItem(it) })
        }

        return FeedPage(added, nextToken, gl)
    }

    private fun toFeedItem(s: SearchItem): FeedItem = FeedItem(
        id = s.id,
        title = s.title,
        channel = s.channel,
        duration = s.duration,
        metaLine = s.channel
    )

    /* ==================== RECURSIVE INNERTUBE JSON PARSER ==================== */

    private fun walkJson(
        node: Any?,
        out: MutableList<FeedItem>,
        seen: HashSet<String>,
        nextToken: Array<String?>
    ) {
        when (node) {
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    walkJson(node.opt(i), out, seen, nextToken)
                }
            }
            is JSONObject -> {
                // Capture first continuation token for "Load more"
                if (nextToken[0] == null) {
                    val cmd = node.optJSONObject("continuationCommand")
                    val tok = cmd?.optString("token", "").orEmpty()
                    if (tok.isNotBlank()) nextToken[0] = tok
                }

                // Classic YouTube video renderers
                val vRenderer = node.optJSONObject("videoRenderer")
                    ?: node.optJSONObject("gridVideoRenderer")
                    ?: node.optJSONObject("compactVideoRenderer")
                    ?: node.optJSONObject("videoWithContextRenderer")
                if (vRenderer != null) {
                    parseClassicVideo(vRenderer)?.let { item ->
                        if (seen.add(item.id)) out += item
                    }
                }

                // Newer YouTube 2025/2026 lockupViewModel renderer
                val lockup = node.optJSONObject("lockupViewModel")
                if (lockup != null) {
                    parseLockupVideo(lockup)?.let { item ->
                        if (seen.add(item.id)) out += item
                    }
                }

                val keys = node.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (k == "videoRenderer" || k == "gridVideoRenderer" ||
                        k == "compactVideoRenderer" || k == "videoWithContextRenderer" ||
                        k == "lockupViewModel"
                    ) continue
                    walkJson(node.opt(k), out, seen, nextToken)
                }
            }
        }
    }

    private fun parseClassicVideo(o: JSONObject): FeedItem? {
        val id = o.optString("videoId", "")
        if (id.length != 11) return null
        val title = textOf(o.optJSONObject("title"))
            .ifBlank { textOf(o.optJSONObject("headline")) }
        if (title.isBlank()) return null

        val duration = textOf(o.optJSONObject("lengthText"))
        // Skip livestreams without a duration
        if (duration.equals("LIVE", ignoreCase = true)) return null

        val channel = textOf(o.optJSONObject("ownerText"))
            .ifBlank { textOf(o.optJSONObject("shortBylineText")) }
            .ifBlank { textOf(o.optJSONObject("longBylineText")) }
        val views = textOf(o.optJSONObject("shortViewCountText"))
            .ifBlank { textOf(o.optJSONObject("viewCountText")) }
        val published = textOf(o.optJSONObject("publishedTimeText"))

        val meta = listOf(channel, views, published)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .joinToString(" • ")

        return FeedItem(
            id = id,
            title = title,
            channel = channel,
            duration = duration,
            metaLine = meta.ifBlank { channel }
        )
    }

    private fun parseLockupVideo(o: JSONObject): FeedItem? {
        val contentType = o.optString("contentType", "")
        if (contentType.isNotBlank() && !contentType.contains("VIDEO", ignoreCase = true)) return null
        val id = o.optString("contentId", "")
        if (id.length != 11) return null

        val metaVm = o.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel") ?: return null
        val title = metaVm.optJSONObject("title")?.optString("content", "").orEmpty()
        if (title.isBlank()) return null

        val parts = mutableListOf<String>()
        val rows = metaVm.optJSONObject("metadata")
            ?.optJSONObject("contentMetadataViewModel")
            ?.optJSONArray("metadataRows")
        if (rows != null) {
            for (r in 0 until rows.length()) {
                val mp = rows.optJSONObject(r)?.optJSONArray("metadataParts") ?: continue
                for (p in 0 until mp.length()) {
                    val txt = mp.optJSONObject(p)?.optJSONObject("text")?.optString("content", "").orEmpty().trim()
                    if (txt.isNotBlank()) parts += txt
                }
            }
        }

        // Extract duration overlay badge if present
        var duration = ""
        val overlays = o.optJSONObject("contentImage")
            ?.optJSONObject("thumbnailViewModel")
            ?.optJSONArray("overlays")
        if (overlays != null) {
            for (i in 0 until overlays.length()) {
                val badges = overlays.optJSONObject(i)
                    ?.optJSONObject("thumbnailOverlayBadgeViewModel")
                    ?.optJSONArray("thumbnailBadges") ?: continue
                for (b in 0 until badges.length()) {
                    val t = badges.optJSONObject(b)
                        ?.optJSONObject("thumbnailBadgeViewModel")
                        ?.optString("text", "").orEmpty().trim()
                    if (t.contains(":")) {
                        duration = t
                        break
                    }
                }
            }
        }

        val channel = parts.firstOrNull().orEmpty()
        val metaLine = parts.joinToString(" • ")
        return FeedItem(
            id = id,
            title = title,
            channel = channel,
            duration = duration,
            metaLine = metaLine.ifBlank { channel }
        )
    }

    private fun textOf(o: JSONObject?): String {
        if (o == null) return ""
        val simple = o.optString("simpleText", "")
        if (simple.isNotBlank()) return simple
        val runs = o.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text", "").orEmpty())
        }
        return sb.toString().trim()
    }
}
