package io.github.kakilangit.hausmeister.core

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private const val TOKEN = "s3cret-token"
private const val CHALLENGE = """{"version":1,"nonce":"ab","expires":120,"added":true}"""

private val command = Command("d", CommandAction.Idea, "play", "-", "ab", 120u, "an idea", "00")

/** Answers every request with [reply] and keeps what was sent. */
private class Fake(
    private val reply: Reply,
) : Transport {
    val sent = mutableListOf<Request>()

    override suspend fun send(request: Request): Reply {
        sent += request
        return reply
    }
}

private fun api(transport: Transport): HausmeisterApi {
    val link = assertNotNull(Link.parse("https://machine.example:8443/#$TOKEN"))
    return HausmeisterApi(link, transport)
}

private fun answered(
    status: Int,
    body: String = "",
): Fake = Fake(Reply.Answered(status, body))

class HausmeisterApiTest {
    @Test
    fun aReadCarriesTheTokenAndNothingOfAPost() =
        runTest {
            val fake = answered(200, CHALLENGE)
            assertEquals(Outcome.Done(Challenge(1u, "ab", 120u)), api(fake).challenge())
            val request = fake.sent.single()
            assertEquals(Method.Get, request.method)
            assertEquals("https://machine.example:8443/api/v1/challenge", request.url)
            assertEquals(mapOf("Authorization" to "Bearer $TOKEN"), request.headers)
            assertNull(request.body)
        }

    @Test
    fun theCallCarriesThePin() =
        runTest {
            val pin = "ab".repeat(32)
            val link = assertNotNull(Link.parse("https://machine.example/#$TOKEN~$pin"))
            val fake = answered(200)
            val api = HausmeisterApi(link, fake)
            api.items()
            api.pair("code", "key")
            assertEquals(listOf<String?>(pin, pin), fake.sent.map { it.pin })
        }

    @Test
    fun itemsAndAPlanAreReadFromTheirRoutes() =
        runTest {
            val empty = """{"version":1,"needs":[],"now":[],"recent":[],"older":2,"warnings":["w"]}"""
            val items = answered(200, empty)
            val read = Items(1u, emptyList(), emptyList(), emptyList(), 2u, listOf("w"))
            assertEquals(Outcome.Done(read), api(items).items())
            assertEquals("https://machine.example:8443/api/v1/items", items.sent.single().url)

            val body =
                """{"version":1,"id":"01AB","title":"t","project":"p","status":"s","approved":"no","pr":"",""" +
                    """"digest":"d","text":"x","checked":""}"""
            val plan = answered(200, body)
            assertEquals(Outcome.Done(Plan(1u, "01AB", "t", "p", "s", "no", "", "d", "x", "")), api(plan).plan("01AB"))
            assertEquals("https://machine.example:8443/api/v1/plans/01AB", plan.sent.single().url)
        }

    @Test
    fun anIdThatWouldChangeTheRouteIsNotSent() =
        runTest {
            val fake = answered(200)
            val ids = listOf("", "..", "a/b", "a?b", "a#b", "a%2F")
            ids.forEach { assertEquals(Outcome.Malformed, api(fake).plan(it), it) }
            assertEquals(emptyList(), fake.sent)
        }

    @Test
    fun aPostCarriesItsTypeAndOrigin() =
        runTest {
            val fake = answered(200, """{"version":1,"device":"d","name":"phone"}""")
            assertEquals(Outcome.Done(Paired(1u, "d", "phone")), api(fake).pair("AB-CD", "04ff"))
            val request = fake.sent.single()
            assertEquals(Method.Post, request.method)
            assertEquals("https://machine.example:8443/api/v1/pair", request.url)
            assertEquals(
                mapOf(
                    "Authorization" to "Bearer $TOKEN",
                    "Content-Type" to "application/json",
                    "Origin" to "https://machine.example:8443",
                ),
                request.headers,
            )
            assertEquals(PairAsk("AB-CD", "04ff"), InterfaceJson.decodeFromString(assertNotNull(request.body)))
        }

    @Test
    fun aCommandIsSentAsItIs() =
        runTest {
            val fake = answered(200, """{"version":1,"said":"done"}""")
            assertEquals(Outcome.Done(Answer(1u, "done")), api(fake).command(command))
            val request = fake.sent.single()
            assertEquals("https://machine.example:8443/api/v1/command", request.url)
            assertEquals(command, InterfaceJson.decodeFromString(assertNotNull(request.body)))
        }

    @Test
    fun eachStatusHasItsOutcome() =
        runTest {
            mapOf<Int, Outcome<Nothing>>(
                401 to Outcome.Token,
                403 to Outcome.Forbidden,
                409 to Outcome.Changed,
                503 to Outcome.Unavailable,
                504 to Outcome.Unavailable,
                201 to Outcome.Failed(201, "said"),
                400 to Outcome.Failed(400, "said"),
                500 to Outcome.Failed(500, "said"),
                502 to Outcome.Failed(502, "said"),
            ).forEach { (status, outcome) -> assertEquals(outcome, api(answered(status, "said")).items(), "$status") }
        }

    @Test
    fun aBodyThatIsNotTheTypeIsMalformed() =
        runTest {
            listOf("", "no", "[]", "{}", """{"version":-1,"nonce":"a","expires":1}""").forEach {
                assertEquals(Outcome.Malformed, api(answered(200, it)).challenge(), it)
            }
        }

    @Test
    fun aBodyOverTheLimitIsMalformed() =
        runTest {
            assertEquals(Outcome.Malformed, api(Fake(Reply.TooLarge)).items())
            val atLimit = CHALLENGE.padEnd(MAX_BODY_BYTES)
            assertIs<Outcome.Done<Challenge>>(api(answered(200, atLimit)).challenge())
            assertEquals(Outcome.Malformed, api(answered(200, "$atLimit ")).challenge())
            // Fewer characters than the limit, more bytes.
            assertEquals(Outcome.Malformed, api(answered(500, "\u00e9".repeat(MAX_BODY_BYTES / 2 + 1))).challenge())
        }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class) // `currentTime` is the only way to read virtual time.
    fun aCallGivesUpAfterTwentySeconds() =
        runTest {
            val silent = Transport { awaitCancellation() }
            assertEquals(Outcome.Unreachable, api(silent).items())
            assertEquals(20_000, currentTime)
        }

    @Test
    fun aCommandIsNeverSentTwice() =
        runTest {
            val unsure = listOf(Reply.Answered(503, ""), Reply.Answered(504, ""), Reply.Answered(409, ""))
            (unsure + Reply.Unreachable + Reply.TooLarge).forEach {
                val fake = Fake(it)
                api(fake).command(command)
                assertEquals(1, fake.sent.size, "$it")
            }
            assertEquals(Outcome.Unreachable, api(Fake(Reply.Unreachable)).command(command))
        }

    @Test
    fun theTokenIsNotPrinted() =
        runTest {
            val fake = answered(200)
            api(fake).pair("code", "key")
            assertFalse(TOKEN in fake.sent.single().toString())
        }
}
