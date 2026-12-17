package com.litetube.tv

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentCallbacks2
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast

/**
 * Lightweight Android TV WebView wrapper for YouTube designed for 1 GB RAM devices.
 * Replaces virtual mouse emulation with native D-Pad spatial focus and remote shortcuts.
 */
class MainActivity : Activity() {

    private lateinit var rootLayout: FrameLayout
    private lateinit var webView: WebView
    private lateinit var fullscreenContainer: FrameLayout
    private lateinit var osdBadge: TextView

    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var controlsModeActive = false

    private val mainHandler = Handler(Looper.getMainLooper())
    private val hideOsdRunnable = Runnable { osdBadge.visibility = View.GONE }

    companion object {
        private const val HOME_URL = "https://m.youtube.com"
        private val ALLOWED_HOST_SUFFIXES = listOf(
            "youtube.com",
            "youtu.be",
            "google.com",
            "gstatic.com",
            "ytimg.com",
            "ggpht.com",
            "googleusercontent.com"
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        buildUi()
        configureWebView()
        enableImmersiveMode()

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState)
        } else {
            webView.loadUrl(HOME_URL)
        }
    }

    private fun buildUi() {
        rootLayout = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
        }

        webView = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.BLACK)
            isFocusable = true
            isFocusableInTouchMode = true
        }

        fullscreenContainer = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.BLACK)
            visibility = View.GONE
        }

        osdBadge = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setPadding(36, 18, 36, 18)
            background = GradientDrawable().apply {
                setColor(Color.argb(210, 20, 20, 20))
                cornerRadius = 24f
                setStroke(2, Color.argb(140, 255, 255, 255))
            }
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply {
                bottomMargin = 56
            }
        }

        rootLayout.addView(webView)
        rootLayout.addView(fullscreenContainer)
        rootLayout.addView(osdBadge)
        setContentView(rootLayout)
        webView.requestFocus()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView() {
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            allowFileAccess = false
            allowContentAccess = false
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val host = request?.url?.host?.lowercase() ?: return false
                val allowed = ALLOWED_HOST_SUFFIXES.any { suffix ->
                    host == suffix || host.endsWith(".$suffix")
                }
                if (!allowed) {
                    showOsd("Enlace externo bloqueado")
                }
                return !allowed
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                injectTvEnhancements()
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view == null) return
                if (customView != null) {
                    callback?.onCustomViewHidden()
                    return
                }
                customView = view
                customViewCallback = callback
                controlsModeActive = false

                fullscreenContainer.addView(
                    view,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
                fullscreenContainer.visibility = View.VISIBLE
                webView.visibility = View.GONE
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                enableImmersiveMode()
                showOsd("OK: Pausa/Play  •  ◀ ▶: ±10s  •  ▲: Controles  •  Atrás: Salir", 3000L)
            }

            override fun onHideCustomView() {
                exitFullscreen()
            }
        }
    }

    private fun exitFullscreen() {
        val view = customView ?: return
        fullscreenContainer.removeView(view)
        fullscreenContainer.visibility = View.GONE
        webView.visibility = View.VISIBLE
        customView = null
        controlsModeActive = false
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        webView.requestFocus()
        enableImmersiveMode()
    }

    /**
     * Injects crisp focus styling for D-Pad navigation and smooth auto-scroll
     * so the highlighted video card stays visible without needing a mouse cursor.
     */
    private fun injectTvEnhancements() {
        val script = """
            (function() {
                if (!document.getElementById('litetube-tv-style')) {
                    var style = document.createElement('style');
                    style.id = 'litetube-tv-style';
                    style.textContent = `
                        *:focus, *:focus-visible {
                            outline: 4px solid #FF3B30 !important;
                            outline-offset: 2px !important;
                            box-shadow: 0 0 14px rgba(255, 59, 48, 0.85) !important;
                            border-radius: 8px !important;
                        }
                        ytm-mealbar-promo-renderer, .upsell-dialog {
                            display: none !important;
                        }
                    `;
                    document.head.appendChild(style);
                }

                if (!window.__liteTubeFocusBound) {
                    window.__liteTubeFocusBound = true;
                    document.addEventListener('focusin', function(e) {
                        var el = e.target;
                        if (el && typeof el.scrollIntoView === 'function') {
                            el.scrollIntoView({ behavior: 'smooth', block: 'center', inline: 'center' });
                        }
                    }, true);
                }
            })();
        """.trimIndent()
        webView.evaluateJavascript(script, null)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        val isDown = event.action == KeyEvent.ACTION_DOWN

        // Global shortcuts (Menu & Search)
        if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_INFO) {
            if (isDown) showQuickMenu()
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_SEARCH) {
            if (isDown) showSearchDialog()
            return true
        }

        // Dedicated media remote keys work both inside and outside fullscreen
        when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                if (isDown) togglePlayPause()
                return true
            }
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                if (isDown) seekVideoBy(10)
                return true
            }
            KeyEvent.KEYCODE_MEDIA_REWIND -> {
                if (isDown) seekVideoBy(-10)
                return true
            }
        }

        // Fullscreen video D-Pad ergonomics
        if (customView != null) {
            if (keyCode == KeyEvent.KEYCODE_BACK) {
                if (isDown) exitFullscreen()
                return true
            }

            if (!controlsModeActive) {
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        if (isDown) togglePlayPause()
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (isDown) seekVideoBy(-10)
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (isDown) seekVideoBy(10)
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        if (isDown) {
                            controlsModeActive = true
                            wakePlayerControls()
                            showOsd("Controles web activos (▼ para volver)")
                        }
                        return true
                    }
                }
            } else {
                // In Web Controls Mode, DPAD_DOWN returns to fast Shortcut Mode
                if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    if (isDown) {
                        controlsModeActive = false
                        showOsd("Atajos: OK Pausa/Play  •  ◀ ▶ ±10s")
                    }
                    return true
                }
            }
        }

        return super.dispatchKeyEvent(event)
    }

    private fun togglePlayPause() {
        val js = """
            (function() {
                var v = document.querySelector('video');
                if (!v) return 'NONE';
                if (v.paused) { v.play(); return 'PLAY'; }
                else { v.pause(); return 'PAUSE'; }
            })();
        """.trimIndent()
        webView.evaluateJavascript(js) { result ->
            when {
                result.contains("PLAY") -> showOsd("▶ Reproduciendo")
                result.contains("PAUSE") -> showOsd("⏸ Pausado")
            }
        }
    }

    private fun seekVideoBy(seconds: Int) {
        val js = """
            (function() {
                var v = document.querySelector('video');
                if (!v || !isFinite(v.duration)) return '';
                var target = Math.max(0, Math.min(v.duration, v.currentTime + ($seconds)));
                v.currentTime = target;
                function fmt(s) {
                    s = Math.floor(s);
                    var m = Math.floor(s / 60);
                    var sec = s % 60;
                    return m + ':' + (sec < 10 ? '0' : '') + sec;
                }
                return fmt(target) + ' / ' + fmt(v.duration);
            })();
        """.trimIndent()
        webView.evaluateJavascript(js) { result ->
            val clean = result.trim('"')
            if (clean.isNotEmpty() && clean != "null") {
                val prefix = if (seconds >= 0) "⏩ +${seconds}s" else "⏪ ${seconds}s"
                showOsd("$prefix  ($clean)")
            }
        }
    }

    private fun wakePlayerControls() {
        val js = """
            (function() {
                var skip = document.querySelector('.ytp-ad-skip-button, .ytp-skip-ad-button, button[aria-label*="Saltar"], button[aria-label*="Skip"]');
                if (skip) { skip.focus(); return; }
                var player = document.querySelector('.html5-video-player, ytm-player');
                if (player) { player.click(); }
                var btn = document.querySelector('.player-controls-content button, .ytp-chrome-controls button');
                if (btn) { btn.focus(); }
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    private fun requestVideoFullscreen() {
        val js = """
            (function() {
                var fsBtn = document.querySelector('button.fullscreen-icon, button[aria-label*="Pantalla completa"], button[aria-label*="Full screen"]');
                if (fsBtn) { fsBtn.click(); return; }
                var v = document.querySelector('video');
                if (v && v.requestFullscreen) { v.requestFullscreen(); }
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    private fun showQuickMenu() {
        val options = arrayOf(
            "🏠 Inicio (YouTube)",
            "🔍 Buscar video",
            "📺 Pantalla completa",
            "🔄 Recargar página",
            "🧹 Liberar memoria (caché)",
            "❌ Salir de LiteTube Vale Tv"
        )
        AlertDialog.Builder(this)
            .setTitle("LiteTube Vale Tv")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> webView.loadUrl(HOME_URL)
                    1 -> showSearchDialog()
                    2 -> requestVideoFullscreen()
                    3 -> webView.reload()
                    4 -> {
                        webView.clearCache(false)
                        Toast.makeText(this, "Caché liberada", Toast.LENGTH_SHORT).show()
                    }
                    5 -> finish()
                }
            }
            .setNegativeButton("Cerrar", null)
            .show()
    }

    private fun showSearchDialog() {
        val input = EditText(this).apply {
            hint = "Escribe qué quieres ver..."
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_SEARCH
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Buscar en YouTube")
            .setView(input)
            .setPositiveButton("Buscar") { _, _ ->
                runSearch(input.text?.toString().orEmpty())
            }
            .setNegativeButton("Cancelar", null)
            .create()

        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                runSearch(input.text?.toString().orEmpty())
                dialog.dismiss()
                true
            } else {
                false
            }
        }
        dialog.show()
        input.requestFocus()
    }

    private fun runSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        if (customView != null) exitFullscreen()
        val encoded = Uri.encode(trimmed)
        webView.loadUrl("$HOME_URL/results?search_query=$encoded")
    }

    private fun showOsd(message: String, durationMs: Long = 1800L) {
        mainHandler.removeCallbacks(hideOsdRunnable)
        osdBadge.text = message
        osdBadge.visibility = View.VISIBLE
        mainHandler.postDelayed(hideOsdRunnable, durationMs)
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (customView != null) {
            exitFullscreen()
            return
        }
        if (webView.canGoBack()) {
            webView.goBack()
            return
        }
        showQuickMenu()
    }

    private fun enableImmersiveMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.let { controller ->
                controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                controller.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                )
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
        webView.onPause()
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
        enableImmersiveMode()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE) {
            webView.clearCache(false)
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(hideOsdRunnable)
        if (customView != null) {
            exitFullscreen()
        }
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.stopLoading()
        webView.destroy()
        super.onDestroy()
    }
}
