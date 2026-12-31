package io.github.kakilangit.hausmeister.core

import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.serializer
import okio.utf8Size

private const val TIMEOUT_MILLIS = 20_000L
private const val OK = 200
private const val UNAUTHORIZED = 401
private const val FORBIDDEN = 403
private const val CONFLICT = 409
private const val UNAVAILABLE = 503
private const val GATEWAY_TIMEOUT = 504

/** A plan id that stays one segment of a path. */
private val segment = Regex("[A-Za-z0-9_-]+")

/** The client interface of the dashboard at [link]. Every request is sent once. */
@Suppress("TooManyFunctions") // one function for each route
public class HausmeisterApi(
    private val link: Link,
    private val transport: Transport,
) {
    private val authorization = mapOf("Authorization" to "Bearer ${link.token}")

    public suspend fun items(): Outcome<Items> = get("items", serializer())

    /** An [id] that is not a plan id is [Outcome.Malformed] and nothing is sent. */
    public suspend fun plan(id: String): Outcome<Plan> =
        if (segment.matches(id)) {
            get("plans/$id", serializer())
        } else {
            Outcome.Malformed
        }

    /** The plan ready to be shown. An [id] that is not a plan id is treated as by [plan]. */
    public suspend fun document(id: String): Outcome<PlanDocument> =
        if (segment.matches(id)) {
            get("plans/$id/document", serializer())
        } else {
            Outcome.Malformed
        }

    public suspend fun queue(): Outcome<Queue> = get("queue", serializer())

    public suspend fun plans(): Outcome<Plans> = get("plans", serializer())

    /** Pairs [publicKey], as [publicKeyHex] gives it, with the code the owner was shown. */
    public suspend fun pair(
        code: String,
        publicKey: String,
    ): Outcome<Paired> = post("pair", InterfaceJson.encodeToString(PairAsk(code, publicKey)), serializer())

    public suspend fun challenge(): Outcome<Challenge> = get("challenge", serializer())

    /** After [Outcome.Unreachable] or [Outcome.Unavailable], ask the owner: the command may have been carried out. */
    public suspend fun command(command: Command): Outcome<Answer> {
        val body = InterfaceJson.encodeToString(command)
        return post("command", body, serializer())
    }

    private suspend fun <T> get(
        path: String,
        type: DeserializationStrategy<T>,
    ): Outcome<T> = call(Request(Method.Get, url(path), authorization, pin = link.pin), type)

    private suspend fun <T> post(
        path: String,
        body: String,
        type: DeserializationStrategy<T>,
    ): Outcome<T> {
        val headers = authorization + mapOf("Content-Type" to "application/json", "Origin" to link.base)
        return call(Request(Method.Post, url(path), headers, body, link.pin), type)
    }

    private fun url(path: String): String = "${link.base}/api/v1/$path"

    private suspend fun <T> call(
        request: Request,
        type: DeserializationStrategy<T>,
    ): Outcome<T> =
        when (val reply = withTimeoutOrNull(TIMEOUT_MILLIS) { transport.send(request) }) {
            null, Reply.Unreachable -> Outcome.Unreachable
            Reply.TooLarge -> Outcome.Malformed
            is Reply.Answered -> read(reply, type)
        }
}

private fun <T> read(
    reply: Reply.Answered,
    type: DeserializationStrategy<T>,
): Outcome<T> {
    if (reply.body.utf8Size() > MAX_BODY_BYTES) return Outcome.Malformed
    return when (reply.status) {
        OK -> decode(reply.body, type)
        UNAUTHORIZED -> Outcome.Token
        FORBIDDEN -> Outcome.Forbidden
        CONFLICT -> Outcome.Changed
        UNAVAILABLE, GATEWAY_TIMEOUT -> Outcome.Unavailable
        else -> Outcome.Failed(reply.status, reply.body)
    }
}

private fun <T> decode(
    body: String,
    type: DeserializationStrategy<T>,
): Outcome<T> =
    try {
        Outcome.Done(InterfaceJson.decodeFromString(type, body))
    } catch (expected: IllegalArgumentException) {
        // A SerializationException is one. Its text quotes the body, so it is not passed on.
        Outcome.Malformed
    }
