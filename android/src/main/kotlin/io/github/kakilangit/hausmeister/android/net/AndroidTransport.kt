package io.github.kakilangit.hausmeister.android.net

import io.github.kakilangit.hausmeister.core.MAX_BODY_BYTES
import io.github.kakilangit.hausmeister.core.Method
import io.github.kakilangit.hausmeister.core.Reply
import io.github.kakilangit.hausmeister.core.Request
import io.github.kakilangit.hausmeister.core.Transport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URISyntaxException
import java.net.URLConnection
import java.util.concurrent.Executor
import kotlin.coroutines.resume

private const val TIMEOUT_MILLIS = 20_000
private const val FIRST_ERROR = 400

/** [Transport] on the platform's `HttpURLConnection`: https only, no redirect followed, nothing logged. */
internal class AndroidTransport(
    private val open: (String) -> URLConnection = { URI(it).toURL().openConnection() },
    private val executor: Executor = Dispatchers.IO.asExecutor(),
) : Transport {
    override suspend fun send(request: Request): Reply {
        if (!request.url.startsWith("https://")) return Reply.Unreachable
        return suspendCancellableCoroutine { continuation ->
            executor.execute {
                val reply =
                    attempt {
                        val connection = open(request.url) as? HttpURLConnection
                        // Closing a socket is network work: not on the cancelling thread, which may be the main one.
                        continuation.invokeOnCancellation { connection?.let { executor.execute(it::disconnect) } }
                        val wanted = connection != null && continuation.isActive
                        if (wanted) exchange(connection, request) else Reply.Unreachable
                    }
                continuation.resume(reply)
            }
        }
    }
}

private fun attempt(exchange: () -> Reply): Reply =
    try {
        exchange()
    } catch (expected: IOException) {
        Reply.Unreachable
    } catch (expected: URISyntaxException) {
        Reply.Unreachable
    } catch (expected: IllegalArgumentException) {
        Reply.Unreachable
    } catch (expected: SecurityException) {
        // A permission to reach the network or the local network is missing.
        Reply.Unreachable
    }

private fun exchange(
    connection: HttpURLConnection,
    request: Request,
): Reply {
    connection.requestMethod =
        when (request.method) {
            Method.Get -> "GET"
            Method.Post -> "POST"
        }
    connection.instanceFollowRedirects = false
    connection.useCaches = false
    connection.connectTimeout = TIMEOUT_MILLIS
    connection.readTimeout = TIMEOUT_MILLIS
    request.headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
    request.body?.let { body ->
        val bytes = body.encodeToByteArray()
        connection.doOutput = true
        // A streamed body cannot be replayed, so the platform does not send a post twice.
        connection.setFixedLengthStreamingMode(bytes.size)
        connection.outputStream.use { it.write(bytes) }
    }
    val status = connection.responseCode
    return if (status < 0) Reply.Unreachable else answer(connection, status)
}

private fun answer(
    connection: HttpURLConnection,
    status: Int,
): Reply {
    val stream = if (status < FIRST_ERROR) connection.inputStream else connection.errorStream
    val bytes = stream?.use { it.readNBytes(MAX_BODY_BYTES + 1) } ?: ByteArray(0)
    return if (bytes.size > MAX_BODY_BYTES) {
        connection.disconnect()
        Reply.TooLarge
    } else {
        Reply.Answered(status, bytes.decodeToString())
    }
}
