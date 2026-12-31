package io.github.kakilangit.hausmeister.core

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

private const val DOCUMENT =
    """{"version":1,"id":"01AB","title":"t","project":"p","repos":["r"],"status":"s","approved":"no","pr":"",""" +
        """"digest":"d","epic":false,"tasks":[{"done":true,"text":"a"}],""" +
        """"sections":[{"name":"Goal","markdown":"m","html":"<p>m</p>"}],"missing":["Tasks"],"text":"x","checked":""}"""

private const val QUEUE =
    """{"version":1,"rows":[{"plan":"01AB","title":"t","project":"p","repos":["r"],"held":true,"waits":"held"},""" +
        """{"plan":"01AC","title":"u","project":"p","repos":[],"held":false}]}"""

private const val PLANS =
    """{"version":1,"plans":[{"id":"01AB","title":"t","project":"p","status":"s","approved":"no","pr":""}],""" +
        """"broken":["b"]}"""

/** Answers every request with [body] and keeps what was sent. */
private class Answering(
    private val body: String,
) : Transport {
    val sent = mutableListOf<Request>()

    override suspend fun send(request: Request): Reply {
        sent += request
        return Reply.Answered(200, body)
    }

    fun api(): HausmeisterApi = HausmeisterApi(assertNotNull(Link.parse("https://machine.example/#s3cret")), this)
}

class DocumentApiTest {
    @Test
    fun documentAndQueueAreReadFromTheirRoutes() =
        runTest {
            val document = Answering(DOCUMENT)
            val read =
                PlanDocument(
                    version = 1u,
                    id = "01AB",
                    title = "t",
                    project = "p",
                    repos = listOf("r"),
                    status = "s",
                    approved = "no",
                    pr = "",
                    digest = "d",
                    epic = false,
                    tasks = listOf(PlanTask(true, "a")),
                    sections = listOf(PlanSection("Goal", "m", "<p>m</p>")),
                    missing = listOf("Tasks"),
                    text = "x",
                    checked = "",
                )
            assertEquals(Outcome.Done(read), document.api().document("01AB"))
            assertEquals("https://machine.example/api/v1/plans/01AB/document", document.sent.single().url)

            val queue = Answering(QUEUE)
            val rows =
                listOf(
                    QueueRow("01AB", "t", "p", listOf("r"), true, "held"),
                    QueueRow("01AC", "u", "p", emptyList(), false),
                )
            assertEquals(Outcome.Done(Queue(1u, rows)), queue.api().queue())
            assertEquals("https://machine.example/api/v1/queue", queue.sent.single().url)

            val plans = Answering(PLANS)
            val listed = Plans(1u, listOf(PlanRow("01AB", "t", "p", "s", "no", "")), listOf("b"))
            assertEquals(Outcome.Done(listed), plans.api().plans())
            assertEquals("https://machine.example/api/v1/plans", plans.sent.single().url)
        }

    @Test
    fun aBadIdSendsNothing() =
        runTest {
            val transport = Answering(DOCUMENT)
            val ids = listOf("../x", "", "..", "a/b", "a?b", "a#b", "a%2F")
            ids.forEach { assertEquals(Outcome.Malformed, transport.api().document(it), it) }
            assertEquals(emptyList(), transport.sent)
        }
}
