package com.nagutos.nyaaandroid

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.intercept.Interceptor
import coil.request.ErrorResult
import coil.request.ImageResult
import com.nagutos.nyaaandroid.ui.components.unproxifyImageUrl

class NyaaApp : Application(), ImageLoaderFactory {
    override fun newImageLoader() = ImageLoader.Builder(this)
        .components { add(ProxyFallbackInterceptor) }
        .build()
}

/** The image proxy refuses some images (e.g. "parameters not valid"): load those from their own host. */
private object ProxyFallbackInterceptor : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val result = chain.proceed(chain.request)
        val direct = (chain.request.data as? String)?.let(::unproxifyImageUrl)
        return if (result is ErrorResult && direct != null) {
            chain.proceed(chain.request.newBuilder().data(direct).build())
        } else result
    }
}
