package com.example.internetapi.di

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.IOException
import okhttp3.Interceptor
import okhttp3.Response

/** Sends requests built for [initialBaseUrl] to the address returned by [currentBaseUrl]. */
class CurrentBaseUrlInterceptor(
    private val initialBaseUrl: String,
    private val currentBaseUrl: () -> String
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val url = request.url.toString()
        val current = currentBaseUrl()
        if (current == initialBaseUrl || !url.startsWith(initialBaseUrl)) return chain.proceed(request)

        val target = current.toHttpUrlOrNull()
            ?.let { (current + url.removePrefix(initialBaseUrl)).toHttpUrlOrNull() }
            ?: throw IOException("Nieprawidłowy adres serwera: $current")
        return chain.proceed(request.newBuilder().url(target).build())
    }
}
