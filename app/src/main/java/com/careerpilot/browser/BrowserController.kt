package com.careerpilot.browser

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONTokener
import java.io.File
import java.lang.ref.WeakReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * One active WebView, per the low-memory design. Tabs are metadata; the rendered
 * WebView instance is reused and released when the browser screen leaves.
 */
@Singleton
class BrowserController @Inject constructor() {

    private var ref: WeakReference<WebView>? = null
    private val main = Handler(Looper.getMainLooper())

    fun attach(view: WebView) {
        ref = WeakReference(view)
    }

    fun detach(view: WebView) {
        if (ref?.get() === view) {
            view.stopLoading()
            view.destroy()
            ref = null
        }
    }

    val isReady: Boolean get() = ref?.get() != null

    fun currentUrlSafe(): String = ref?.get()?.url.orEmpty()

    suspend fun open(url: String): String = withContext(Dispatchers.Main) {
        val target = normalizeUrl(url)
        if (target == null) return@withContext errorJson("Only http and https URLs can be opened")
        val view = ref?.get() ?: return@withContext errorJson("Browser is not open. Open the Browser workspace first.")
        view.loadUrl(target)
        okJson(mapOf("opened" to target))
    }

    suspend fun back(): String = withContext(Dispatchers.Main) {
        val view = ref?.get() ?: return@withContext errorJson("Browser is not open")
        if (view.canGoBack()) {
            view.goBack(); okJson(mapOf("went" to "back"))
        } else errorJson("No history to go back to")
    }

    suspend fun forward(): String = withContext(Dispatchers.Main) {
        val view = ref?.get() ?: return@withContext errorJson("Browser is not open")
        if (view.canGoForward()) {
            view.goForward(); okJson(mapOf("went" to "forward"))
        } else errorJson("No forward history")
    }

    suspend fun extract(): String {
        val raw = evaluate(DomScripts.EXTRACT)
        return raw.ifBlank { errorJson("No page content available") }
    }

    suspend fun meta(): String = evaluate(DomScripts.PAGE_META)

    suspend fun click(selector: String): String = evaluate(DomScripts.click(selector))

    suspend fun clickByText(text: String): String = evaluate(DomScripts.clickByText(text))

    suspend fun type(selector: String, value: String): String = evaluate(DomScripts.type(selector, value))

    suspend fun fillForm(selector: String, value: String): String = evaluate(DomScripts.fill(selector, value))

    suspend fun scroll(direction: String): String = evaluate(DomScripts.scroll(direction))

    suspend fun waitForPage(timeoutMs: Long = 8000): String {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val meta = meta()
            if (meta.contains("\"readyState\":\"complete\"") || meta.contains("\"readyState\": \"complete\"")) {
                return okJson(mapOf("ready" to true))
            }
            delay(400)
        }
        return errorJson("Page did not finish loading within ${'$'}timeoutMs ms")
    }

    suspend fun screenshot(directory: File): String = withContext(Dispatchers.Main) {
        val view = ref?.get() ?: return@withContext errorJson("Browser is not open")
        val width = view.width.takeIf { it > 0 } ?: return@withContext errorJson("Browser has no size yet")
        val height = view.height.takeIf { it > 0 } ?: return@withContext errorJson("Browser has no size yet")
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        view.draw(canvas)
        val file = File(directory, "browser_${System.currentTimeMillis()}.png")
        file.outputStream().use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 92, stream)
        }
        bitmap.recycle()
        okJson(mapOf("saved" to file.name, "width" to width, "height" to height))
    }

    private suspend fun evaluate(script: String): String = suspendCancellableCoroutine { cont ->
        main.post {
            val view = ref?.get()
            if (view == null) {
                cont.resume(errorJson("Browser is not open. Open the Browser workspace first."))
                return@post
            }
            runCatching {
                view.evaluateJavascript(script) { result ->
                    cont.resume(decodeJsResult(result))
                }
            }.onFailure { cont.resume(errorJson(it.message ?: "Script failed")) }
        }
    }

    private fun decodeJsResult(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null") return ""
        val parsed = runCatching { JSONTokener(raw).nextValue() }.getOrNull()
        return when (parsed) {
            is String -> parsed
            null -> raw
            else -> parsed.toString()
        }
    }

    private fun normalizeUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        val candidate = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else if (trimmed.contains(" ")) {
            "https://www.google.com/search?q=" + android.net.Uri.encode(trimmed)
        } else {
            "https://$trimmed"
        }
        return if (candidate.startsWith("http://") || candidate.startsWith("https://")) candidate else null
    }

    private fun okJson(values: Map<String, Any?>) =
        (values.entries.joinToString(",") { (k, v) -> "\"$k\":${if (v is Number) v else "\"$v\""}" })
            .let { "{\"ok\":true,$it}" }

    private fun errorJson(message: String) = "{\"ok\":false,\"error\":\"${message.replace("\"", "'")}\"}"
}
