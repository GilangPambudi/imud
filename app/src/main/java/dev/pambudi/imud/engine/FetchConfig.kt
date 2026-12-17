package dev.pambudi.imud.engine

import dev.pambudi.imud.data.Settings

/** Every knob of a snapshot run, read once from Settings when the run starts. */
data class FetchConfig(
    /**
     * "webview": requests run inside a hidden Instagram WebView (tested). "native": the app's own HTTP client with
     * the WebView's cookies. "app" (experiment): the Instagram Android app's API on i.instagram.com, big pages.
     */
    val engine: String = "webview",
    /** "auto": JSON profile API, then the profile page as fallback. "api" or "html": only that one. */
    val profileSource: String = "auto",
    val pageSize: Int = 12,
    val pauseMinMs: Long = 2_500,
    val pauseMaxMs: Long = 4_000,
    val requestTimeoutMs: Long = 30_000,
    /** Retries of one request after a network error, timeout or server error (5xx). */
    val maxRetries: Int = 6,
    /** How long a run waits for the internet to come back before it gives up. */
    val offlineWaitMs: Long = 15 * 60_000L,
    /** Rest after HTTP 429, and how many rests a run may take. */
    val restMs: Long = 72_000,
    val maxRests: Int = 3,
    /** After a 429, slow the pauses down (up to 3x) and speed back up after a run of good pages. */
    val adaptivePace: Boolean = true,
    /** Search by username prefix to fill a list that pagination left short of 98%. */
    val gapSearch: Boolean = true,
    /** Budget of searches per list per run, and the longest prefix a full answer is split into. */
    val maxSearches: Int = 40,
    val maxPrefix: Int = 2,
    /** Most requests in any 60 minutes (0 = no limit); over it the run waits. */
    val hourlyCap: Int = 200,
    /** Start over from the saved cursor after a run breaks on the network, a stall or a dead WebView. */
    val autoRecover: Boolean = true,
    val maxRecoveries: Int = 3,
    /** No sign of life from a run for this long counts as stuck. */
    val stallMs: Long = 3 * 60_000L,
    /** Log every request, not only problems. */
    val verboseLog: Boolean = true,
) {
    companion object {
        /** The Instagram app asks for big pages; the server answers up to about 200 accounts each. */
        const val APP_PAGE_SIZE = 200

        fun from(s: Settings): FetchConfig {
            val (min, max) = when (s.fetchSpeed) {
                "slow" -> 4_000L to 7_000L
                "fast" -> 1_200L to 2_500L
                else -> 2_500L to 4_000L
            }
            val timeout = s.requestTimeoutSec.coerceIn(5, 120) * 1000L
            val (searches, prefix) = when (s.searchDepth) {
                "deep" -> 160 to 3
                "normal" -> 80 to 2
                else -> 40 to 2
            }
            return FetchConfig(
                engine = s.fetchEngine.takeIf { it in listOf("native", "app") } ?: "webview",
                // The app API has no profile page; its JSON profile endpoint is the one that works there.
                profileSource = if (s.fetchEngine == "app") "api" else s.profileSource.takeIf { it in listOf("auto", "api", "html") } ?: "auto",
                pageSize = if (s.fetchEngine == "app") APP_PAGE_SIZE else s.pageSize.coerceIn(12, 100),
                pauseMinMs = min,
                pauseMaxMs = max,
                requestTimeoutMs = timeout,
                maxRetries = s.maxRetries.coerceIn(0, 20),
                offlineWaitMs = s.offlineWaitMin.coerceIn(1, 120) * 60_000L,
                restMs = s.restSec.coerceIn(30, 900) * 1000L,
                maxRests = s.maxRests.coerceIn(0, 10),
                adaptivePace = s.adaptivePace,
                gapSearch = s.gapSearch,
                maxSearches = searches,
                maxPrefix = prefix,
                hourlyCap = s.hourlyCap.coerceAtLeast(0),
                autoRecover = s.autoRecover,
                stallMs = maxOf(3 * 60_000L, timeout * 3),
                verboseLog = s.verboseLog,
            )
        }
    }

    fun describe(): String =
        "engine=$engine profile=$profileSource page=$pageSize pause=${pauseMinMs}-${pauseMaxMs}ms timeout=${requestTimeoutMs}ms " +
            "retries=$maxRetries offlineWait=${offlineWaitMs / 60_000}m rest=${restMs / 1000}s x$maxRests " +
            "adaptive=$adaptivePace gapSearch=$gapSearch x$maxSearches/${maxPrefix}ch hourlyCap=$hourlyCap autoRecover=$autoRecover"
}
