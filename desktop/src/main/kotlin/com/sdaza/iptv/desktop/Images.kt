package com.sdaza.iptv.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jetbrains.skia.Image
import java.util.Collections

class Posters(private val http: OkHttpClient, private val userAgent: () -> String) {
    private val cache = Collections.synchronizedMap(
        object : LinkedHashMap<String, ImageBitmap>(128, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > 250
        },
    )

    @Composable
    fun Image(url: String?, modifier: Modifier, scale: ContentScale = ContentScale.Fit) {
        if (url.isNullOrBlank()) {
            Box(modifier.background(Palette.LogoTile))
            return
        }
        var bitmap by remember(url) { mutableStateOf(cache[url]) }
        LaunchedEffect(url) {
            if (bitmap != null) return@LaunchedEffect
            val loaded = withContext(Dispatchers.IO) { fetch(url) } ?: return@LaunchedEffect
            cache[url] = loaded
            bitmap = loaded
        }
        if (bitmap != null) {
            androidx.compose.foundation.Image(
                bitmap = bitmap!!,
                contentDescription = null,
                modifier = modifier,
                contentScale = scale,
            )
        } else {
            Box(modifier.background(Palette.LogoTile))
        }
    }

    private fun fetch(url: String): ImageBitmap? = try {
        val request = Request.Builder().url(url).header("User-Agent", userAgent()).build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val bytes = response.body?.bytes() ?: return null
            Image.makeFromEncoded(bytes).toComposeImageBitmap()
        }
    } catch (_: Exception) {
        null
    }
}
