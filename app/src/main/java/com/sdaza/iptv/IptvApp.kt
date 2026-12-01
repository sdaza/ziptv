package com.sdaza.iptv

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory

class IptvApp : Application(), ImageLoaderFactory {

    // Logo hosts often send no-cache headers; logos rarely change, so cache them regardless.
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .respectCacheHeaders(false)
            .crossfade(true)
            .build()
}
