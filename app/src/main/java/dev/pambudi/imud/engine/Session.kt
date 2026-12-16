package dev.pambudi.imud.engine

import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView

object Session {
    const val HOME_URL = "https://www.instagram.com/"
    const val LOGIN_URL = "https://www.instagram.com/accounts/login/"

    private fun cookies(): Map<String, String> = runCatching {
        CookieManager.getInstance().getCookie(HOME_URL).orEmpty().split(";").mapNotNull { part ->
            val i = part.indexOf('=')
            if (i <= 0) null else part.substring(0, i).trim() to part.substring(i + 1).trim()
        }.toMap()
    }.getOrDefault(emptyMap())

    fun isLoggedIn(): Boolean = !cookies()["sessionid"].isNullOrBlank()

    fun userId(): String? = cookies()["ds_user_id"]?.takeIf { it.isNotBlank() }

    fun configure(webView: WebView) {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }
    }

    fun flush() {
        runCatching { CookieManager.getInstance().flush() }
    }

    fun logout() {
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
    }
}
