package com.example.internetapi.di

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** The last interceptor records what would be sent and answers itself, so nothing reaches a network. */
class CurrentBaseUrlInterceptorTest {

    private val sent = mutableListOf<Request>()

    @Volatile
    private var current = INITIAL

    private val client = OkHttpClient.Builder()
        .addInterceptor(CurrentBaseUrlInterceptor(INITIAL) { current })
        .addInterceptor { chain ->
            sent += chain.request()
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body("".toResponseBody(null))
                .build()
        }
        .build()

    @Test
    fun unchangedAddress_leavesTheRequestAsItIs() {
        get("${INITIAL}account?month=-1")

        assertEquals(listOf("${INITIAL}account?month=-1"), sentUrls())
    }

    @Test
    fun otherHostAndPort_receiveTheSamePathAndQuery() {
        current = "http://10.0.0.2:9090/api/"

        get("${INITIAL}account/2/operations?month=-1&name=a%20b%2Fc")

        assertEquals(listOf("http://10.0.0.2:9090/api/account/2/operations?month=-1&name=a%20b%2Fc"), sentUrls())
    }

    @Test
    fun otherSchemeAndLongerPrefix_replaceThoseOfTheInitialAddress() {
        current = "https://example.test/home/budget/api/"

        get("${INITIAL}account")

        assertEquals(listOf("https://example.test/home/budget/api/account"), sentUrls())
    }

    @Test
    fun shorterPrefix_replacesTheInitialOne() {
        current = "http://10.0.0.2:8080/"

        get("${INITIAL}account/2")

        assertEquals(listOf("http://10.0.0.2:8080/account/2"), sentUrls())
    }

    @Test
    fun currentAddress_isReadForEveryRequest() {
        current = "http://10.0.0.2:8080/api/"
        get("${INITIAL}account")
        current = "http://10.0.0.3:8080/api/"
        get("${INITIAL}account")
        current = INITIAL
        get("${INITIAL}account")

        assertEquals(
            listOf("http://10.0.0.2:8080/api/account", "http://10.0.0.3:8080/api/account", "${INITIAL}account"),
            sentUrls()
        )
    }

    @Test
    fun methodBodyAndHeaders_arePreserved() {
        current = "http://10.0.0.2:8080/api/"
        val request = Request.Builder()
            .url("${INITIAL}account/transfer")
            .header("Idempotency-Key", "abc")
            .post("""{"value":1}""".toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().close()

        val result = sent.single()
        assertEquals("http://10.0.0.2:8080/api/account/transfer", result.url.toString())
        assertEquals("POST", result.method)
        assertEquals("abc", result.header("Idempotency-Key"))
        val body = Buffer().also { result.body!!.writeTo(it) }.readUtf8()
        assertEquals("""{"value":1}""", body)
    }

    @Test
    fun requestOutsideTheInitialAddress_isNotChanged() {
        current = "http://10.0.0.2:8080/api/"

        get("http://other.test:8080/api/account")

        assertEquals(listOf("http://other.test:8080/api/account"), sentUrls())
    }

    @Test
    fun unparsableAddress_failsAndSendsNothing() {
        listOf("", "not an address", "http://", "ftp://10.0.0.2/api/", "http://10.0.0.2:99999/api/").forEach {
            current = it
            val failure = runCatching { get("${INITIAL}account") }.exceptionOrNull()

            assertTrue("'$it' gave $failure", failure is IOException)
            assertEquals("'$it'", emptyList<String>(), sentUrls())
        }
    }

    private fun get(url: String) {
        client.newCall(Request.Builder().url(url).build()).execute().close()
    }

    private fun sentUrls() = sent.map { it.url.toString() }

    private companion object {
        const val INITIAL = "http://initial.test:8080/api/"
    }
}
