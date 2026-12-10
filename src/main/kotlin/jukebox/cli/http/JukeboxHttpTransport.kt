package jukebox.cli.http

import java.io.IOException
import java.io.InterruptedIOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.http.HttpTimeoutException
import java.nio.charset.StandardCharsets.UTF_8
import java.time.Duration
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

private const val DEFAULT_CONNECT_TIMEOUT_SECONDS = 2L
private const val DEFAULT_REQUEST_TIMEOUT_SECONDS = 5L

private val defaultConnectTimeout = Duration.ofSeconds(DEFAULT_CONNECT_TIMEOUT_SECONDS)
private val defaultRequestTimeout = Duration.ofSeconds(DEFAULT_REQUEST_TIMEOUT_SECONDS)

/** Raw HTTP transport; HTTP status and body interpretation belongs to the service adapter. */
class JukeboxHttpTransport(
    baseUri: URI,
    connectTimeout: Duration = defaultConnectTimeout,
    requestTimeout: Duration = defaultRequestTimeout,
) {
    private val origin = validateOrigin(baseUri)
    private val timeoutNanos = requestTimeout.also {
        require(!it.isNegative && !it.isZero) { "Request timeout must be positive" }
    }.toNanos()
    private val client = HttpClient.newBuilder()
        .connectTimeout(connectTimeout)
        .followRedirects(HttpClient.Redirect.NEVER)
        .build()

    fun get(apiPath: String): HttpResponse<String> = send(apiPath, "GET")

    fun post(apiPath: String, jsonBody: String? = null): HttpResponse<String> = send(apiPath, "POST", jsonBody)

    fun delete(apiPath: String): HttpResponse<String> = send(apiPath, "DELETE")

    private fun send(apiPath: String, method: String, jsonBody: String? = null): HttpResponse<String> {
        val builder = HttpRequest.newBuilder(resolvePath(apiPath))
            .timeout(Duration.ofNanos(timeoutNanos))
            .header("Accept", "application/json")
        val publisher = if (jsonBody == null) {
            HttpRequest.BodyPublishers.noBody()
        } else {
            builder.header("Content-Type", "application/json")
            HttpRequest.BodyPublishers.ofString(jsonBody, UTF_8)
        }
        val request = builder.method(method, publisher).build()
        val exchange = client.sendAsync(request, HttpResponse.BodyHandlers.ofString(UTF_8))
        try {
            // This deadline includes consuming the response body, not just receiving headers.
            return exchange.get(timeoutNanos, TimeUnit.NANOSECONDS)
        } catch (error: TimeoutException) {
            exchange.cancel(true)
            throw HttpTimeoutException("Jukebox HTTP request timed out").apply { initCause(error) }
        } catch (error: InterruptedException) {
            exchange.cancel(true)
            Thread.currentThread().interrupt()
            throw InterruptedIOException("Jukebox HTTP request interrupted").apply { initCause(error) }
        } catch (error: ExecutionException) {
            throwExchangeFailure(error)
        }
    }

    private fun throwExchangeFailure(error: ExecutionException): Nothing {
        val cause = error.cause
        throw when (cause) {
            is IOException, is RuntimeException, is Error -> cause
            else -> IOException("Jukebox HTTP request failed", cause)
        }
    }

    private fun resolvePath(apiPath: String): URI {
        val relative = URI.create(apiPath)
        require(apiPath.startsWith("/") && !relative.isAbsolute && relative.rawAuthority == null) {
            "API path must be relative to the configured service origin and start with /"
        }
        require(relative.rawFragment == null) { "API path must not contain a fragment" }
        return origin.resolve(relative)
    }

    private fun validateOrigin(uri: URI): URI {
        require(uri.scheme?.lowercase() in setOf("http", "https") && !uri.host.isNullOrBlank()) {
            "Service origin must be an absolute HTTP or HTTPS URL"
        }
        require(uri.userInfo == null && uri.rawQuery == null && uri.rawFragment == null) {
            "Service origin must not contain credentials, a query, or a fragment"
        }
        require(uri.path.isNullOrEmpty() || uri.path == "/") { "Service origin must not contain a path" }
        return uri
    }
}
