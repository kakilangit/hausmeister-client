package io.github.kakilangit.hausmeister.android.net

import io.github.kakilangit.hausmeister.core.MAX_BODY_BYTES
import io.github.kakilangit.hausmeister.core.Method
import io.github.kakilangit.hausmeister.core.Reply
import io.github.kakilangit.hausmeister.core.Request
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import java.security.cert.Certificate
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.concurrent.Executor
import javax.net.ssl.HttpsURLConnection

private const val URL = "https://machine.example/api/v1/command"

private class FakeConnection(
    private val status: Int = 200,
    private val reply: ByteArray = "{}".toByteArray(),
    private val failure: IOException? = null,
) : HttpURLConnection(URI(URL).toURL()) {
    val sent = ByteArrayOutputStream()
    val headers = mutableMapOf<String, String>()
    var disconnected = false
    val streamedLength get() = fixedContentLength

    override fun setRequestProperty(
        key: String,
        value: String,
    ) {
        headers[key] = value
    }

    override fun getOutputStream() = sent

    override fun getResponseCode(): Int = failure?.let { throw it } ?: status

    override fun getInputStream(): InputStream {
        if (status >= 400) throw IOException("an error status")
        return ByteArrayInputStream(reply)
    }

    override fun getErrorStream() = ByteArrayInputStream(reply)

    override fun connect() = Unit

    override fun disconnect() {
        disconnected = true
    }

    override fun usingProxy() = false
}

private class FakeHttpsConnection : HttpsURLConnection(URI(URL).toURL()) {
    override fun getResponseCode(): Int = 200

    override fun getInputStream(): InputStream = ByteArrayInputStream("{}".toByteArray())

    override fun getCipherSuite(): String = "none"

    override fun getLocalCertificates(): Array<Certificate> = emptyArray()

    override fun getServerCertificates(): Array<Certificate> = emptyArray()

    override fun connect() = Unit

    override fun disconnect() = Unit

    override fun usingProxy() = false
}

private fun certificate(name: String): X509Certificate =
    checkNotNull(TransportTest::class.java.getResourceAsStream("/$name.crt")).use {
        CertificateFactory.getInstance("X.509").generateCertificate(it) as X509Certificate
    }

private fun digest(certificate: X509Certificate): String =
    MessageDigest.getInstance("SHA-256").digest(certificate.encoded).joinToString("") { "%02x".format(it) }

public class TransportTest {
    private val now = Executor { it.run() }

    private fun send(
        connection: FakeConnection,
        request: Request = Request(Method.Get, URL, emptyMap()),
    ): Reply = runBlocking { AndroidTransport({ connection }, now).send(request) }

    @Test
    public fun aPostCarriesItsHeadersAndBodyOnce() {
        val connection = FakeConnection()
        val headers = mapOf("Authorization" to "Bearer t", "Origin" to "https://machine.example")

        send(connection, Request(Method.Post, URL, headers, "{\"a\":\"ü\"}"))

        assertEquals("POST", connection.requestMethod)
        assertEquals(headers, connection.headers)
        assertEquals("{\"a\":\"ü\"}", connection.sent.toString("UTF-8"))
        // A streamed body cannot be sent again, so the platform does not retry it.
        assertEquals(connection.sent.size(), connection.streamedLength)
    }

    @Test
    public fun noRedirectIsFollowedAndEveryWaitIsLimited() {
        val connection = FakeConnection(status = 302)

        val reply = send(connection)

        assertEquals(Reply.Answered(302, "{}"), reply)
        assertEquals("GET", connection.requestMethod)
        assertFalse(connection.instanceFollowRedirects)
        assertFalse(connection.useCaches)
        assertEquals(20_000, connection.connectTimeout)
        assertEquals(20_000, connection.readTimeout)
    }

    @Test
    public fun aRefusalKeepsItsStatusAndBody() {
        assertEquals(Reply.Answered(403, "no"), send(FakeConnection(status = 403, reply = "no".toByteArray())))
    }

    @Test
    public fun nothingIsOpenedForAnAddressThatIsNotHttps() {
        var opened = false
        val transport =
            AndroidTransport({
                opened = true
                FakeConnection()
            }, now)

        val plain = Request(Method.Get, "http://machine.example/api/v1/items", emptyMap())
        val reply = runBlocking { transport.send(plain) }

        assertEquals(Reply.Unreachable, reply)
        assertFalse(opened)
    }

    @Test
    public fun aBodyOfTheLimitIsReadAndOneByteMoreIsNot() {
        val whole = send(FakeConnection(reply = ByteArray(MAX_BODY_BYTES) { 'a'.code.toByte() }))
        val over = FakeConnection(reply = ByteArray(MAX_BODY_BYTES + 1))

        assertEquals(MAX_BODY_BYTES, (whole as Reply.Answered).body.length)
        assertEquals(Reply.TooLarge, send(over))
        assertTrue(over.disconnected)
    }

    @Test
    public fun aFailedConnectionIsUnreachable() {
        assertEquals(Reply.Unreachable, send(FakeConnection(failure = IOException("reset"))))
        assertEquals(Reply.Unreachable, send(FakeConnection(status = -1)))
    }

    @Test
    public fun trustsOnlyThePinnedCertificate() {
        val pinned = certificate("pinned")
        val other = certificate("other")
        val trust = PinnedTrust(digest(pinned))

        trust.checkServerTrusted(arrayOf(pinned), "ECDHE_ECDSA")
        // Only the leaf counts: the pinned one further up a chain is not enough.
        listOf(arrayOf(other), arrayOf(other, pinned), emptyArray()).forEach { chain ->
            assertThrows(CertificateException::class.java) { trust.checkServerTrusted(chain, "ECDHE_ECDSA") }
        }
        assertThrows(CertificateException::class.java) { trust.checkClientTrusted(arrayOf(pinned), "EC") }
    }

    @Test
    public fun aPinnedRequestReplacesTheFactoryAndNotTheHostnameVerifier() {
        val connection = FakeHttpsConnection()
        val factory = connection.sslSocketFactory
        val verifier = connection.hostnameVerifier
        val request = Request(Method.Get, URL, emptyMap(), pin = "ab".repeat(32))

        val reply = runBlocking { AndroidTransport({ connection }, now).send(request) }

        assertEquals(Reply.Answered(200, "{}"), reply)
        assertNotSame(factory, connection.sslSocketFactory)
        assertSame(verifier, connection.hostnameVerifier)
    }

    @Test
    public fun unpinnedKeepsTheSystemsTrust() {
        val connection = FakeHttpsConnection()
        val factory = connection.sslSocketFactory
        val verifier = connection.hostnameVerifier

        val reply = runBlocking { AndroidTransport({ connection }, now).send(Request(Method.Get, URL, emptyMap())) }

        assertEquals(Reply.Answered(200, "{}"), reply)
        assertSame(factory, connection.sslSocketFactory)
        assertSame(verifier, connection.hostnameVerifier)
    }

    @Test
    public fun aPinnedRequestIsNotSentOnAConnectionThatIsNotHttps() {
        val connection = FakeConnection()

        val reply = send(connection, Request(Method.Post, URL, emptyMap(), "x", "ab".repeat(32)))

        assertEquals(Reply.Unreachable, reply)
        assertEquals(0, connection.sent.size())
    }

    @Test
    public fun aCancelledRequestIsDisconnectedAndNotSent() {
        val waiting = ArrayDeque<Runnable>()
        val connection = FakeConnection()
        val transport = AndroidTransport({ connection }) { waiting.add(it) }

        runBlocking {
            val post = Request(Method.Post, URL, emptyMap(), "x")
            val call = launch(start = CoroutineStart.UNDISPATCHED) { transport.send(post) }
            call.cancelAndJoin()
        }
        while (waiting.isNotEmpty()) waiting.removeFirst().run()

        assertTrue(connection.disconnected)
        assertEquals(0, connection.sent.size())
    }
}
