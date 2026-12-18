package com.yandex.divkit.benchmark

import android.annotation.SuppressLint
import android.content.Context
import com.yandex.div.core.DivKit
import com.yandex.div.core.json.JsonObject
import com.yandex.div.glide.GlideDivImageLoader
import com.yandex.div.histogram.HistogramBridge
import com.yandex.div.histogram.HistogramFilter
import com.yandex.div.histogram.RenderConfiguration
import com.yandex.divkit.benchmark.div.DemoDivImageLoaderWrapper
import com.yandex.divkit.benchmark.div.histogram.DemoHistogramConfiguration
import com.yandex.divkit.benchmark.div.histogram.LoggingHistogramBridge
import com.yandex.divkit.benchmark.utils.NaiveSSLContext
import okhttp3.OkHttpClient
import okhttp3.internal.http2.Header
import okhttp3.internal.toHeaderList
import okhttp3.internal.toHeaders

@SuppressLint("StaticFieldLeak")
internal object Container {
    lateinit var context: Context
        private set

    private val httpHeaders by lazy {
        val hosts = JsonObject(BuildConfig.HTTP_HEADERS)
        hosts.keys.associateWith { host ->
            val headers = hosts.getObject(host)
            headers.keys.map { name -> Header(name, headers.getString(name)) }
        }
    }

    private val httpClientBuilder = OkHttpClient.Builder()
        .sslSocketFactory(
            NaiveSSLContext.getInstance("TLS").socketFactory,
            NaiveSSLContext.NaiveTrustManager()
        )
        .addNetworkInterceptor {
            val request = it.request()
            val host = request.url.host

            val headerList = request.headers.toHeaderList() + httpHeaders[host].orEmpty()

            it.proceed(
                request.newBuilder()
                    .headers(headerList.toHeaders())
                    .build()
            )
        }

    val httpClient = httpClientBuilder.build()

    val imageLoader by lazy {
        val loader = GlideDivImageLoader(context)
        DemoDivImageLoaderWrapper(loader)
    }

    val histogramConfiguration by lazy {
        val histogramBridge: HistogramBridge by lazy(::LoggingHistogramBridge)
        val renderConfiguration by lazy {
            RenderConfiguration(
                measureFilter = HistogramFilter.ON,
                layoutFilter = HistogramFilter.ON,
                drawFilter = HistogramFilter.ON,
                prepareFilter = HistogramFilter.ON,
            )
        }
        DemoHistogramConfiguration(
            histogramBridge = { histogramBridge },
            renderConfiguration = { renderConfiguration },
        )
    }

    val parsingHistogramReporter by lazy {
        DivKit.getInstance(context).parsingHistogramReporter
    }

    val histogramReporterDelegate by lazy {
        DivKit.getInstance(context).histogramReporterDelegate
    }

    fun initialize(context: Context) {
        this.context = context
    }
}
