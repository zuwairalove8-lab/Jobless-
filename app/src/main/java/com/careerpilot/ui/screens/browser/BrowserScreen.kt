package com.careerpilot.ui.screens.browser

import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import com.careerpilot.ui.components.Panel
import com.careerpilot.ui.components.Pill
import com.careerpilot.ui.components.PrimaryButton
import com.careerpilot.ui.components.ScreenScaffold
import com.careerpilot.ui.theme.Accent
import com.careerpilot.ui.theme.Ink
import com.careerpilot.ui.theme.Mint
import com.careerpilot.ui.theme.Outline
import com.careerpilot.ui.theme.Surface1
import com.careerpilot.ui.theme.Surface2
import com.careerpilot.ui.theme.TextPrimary
import com.careerpilot.ui.theme.TextSecondary

@Composable
fun BrowserScreen(viewModel: BrowserViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsState()
    var webView by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            webView?.let { view ->
                runCatching { view.stopLoading() }
                runCatching { (view.parent as? ViewGroup)?.removeView(view) }
                runCatching { view.destroy() }
            }
            webView = null
        }
    }

    ScreenScaffold(
        title = "Browser",
        subtitle = ui.title.take(48),
        trailing = { Pill(if (ui.busy) "working" else "ready", if (ui.busy) Accent else Mint) }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = ui.url,
                onValueChange = viewModel::onUrlChanged,
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text("Search or enter address", color = TextSecondary) },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Accent,
                    unfocusedBorderColor = Outline,
                    cursorColor = Accent,
                    focusedContainerColor = Surface2,
                    unfocusedContainerColor = Surface2,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = viewModel::navigate,
                modifier = Modifier.size(48.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Accent, contentColor = Ink)
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = "Go")
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(onClick = viewModel::back) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = TextSecondary)
            }
            IconButton(onClick = viewModel::forward) {
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, "Forward", tint = TextSecondary)
            }
            IconButton(onClick = viewModel::extract) {
                Icon(Icons.Outlined.Code, "Extract DOM", tint = Mint)
            }
            IconButton(onClick = viewModel::screenshot) {
                Icon(Icons.Outlined.PhotoCamera, "Screenshot", tint = TextSecondary)
            }
            Spacer(Modifier.weight(1f))
            Text(
                if (ui.highPerformance) "high perf" else "1 active tab",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(Surface1)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.setSupportZoom(true)
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        webChromeClient = object : WebChromeClient() {
                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                view?.url?.let { viewModel.onPageLoaded(it, title) }
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (url != null) viewModel.onPageLoaded(url, view?.title)
                            }
                        }
                        loadUrl(ui.url)
                        viewModel.controller.attach(this)
                        webView = this
                    }
                },
                update = { view ->
                    if (view.url.isNullOrBlank()) view.loadUrl(ui.url)
                }
            )
        }

        if (ui.output.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "BROWSER OUTPUT",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "clear",
                        style = MaterialTheme.typography.labelSmall,
                        color = Accent,
                        modifier = Modifier.padding(4.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .heightIn(max = 120.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        ui.output,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Page text, not screenshots, drives the agent.",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                modifier = Modifier.weight(1f)
            )
            PrimaryButton("Scroll", viewModel::scrollDown, Modifier.width(110.dp))
        }
        Spacer(Modifier.height(12.dp))
    }
}
