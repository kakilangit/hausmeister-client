package dev.rttf.hausmeister.android.plan

import dev.rttf.hausmeister.android.plan.SpecLine.Entry
import dev.rttf.hausmeister.android.plan.SpecLine.Group
import dev.rttf.hausmeister.android.plan.SpecLine.Raw
import dev.rttf.hausmeister.android.plan.SpecValue.Chips
import dev.rttf.hausmeister.android.plan.SpecValue.Words
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

private val pieces =
    listOf(
        "[[",
        "]]",
        "[",
        "]",
        " ",
        "  ",
        "\n",
        "=",
        " = ",
        "\"",
        "\\",
        ",",
        "#",
        "{",
        "}",
        "-",
        "_",
        "\r",
        "check",
        "needs",
        "pot",
        "fern7",
        "40",
        "true",
        "\u00e9",
        "\u2028",
    )

public class SpecLinesTest {
    @Test
    public fun eachKindOfSpecLine() {
        val lines =
            """
            [[criteria]]
              [water]

            check = ["sh", "-c", "pour"]
            kind = "plan"
            needs = ["reading"]
            touches = [ "a/**", "b/**" ]
            size = 160
            done = true
            list = [
            none = []
            two = "a" "b"
            path = "a\\b"
            mixed = ["a", 1]
            # a comment
              "fern",
            """.trimIndent()

        assertEquals(
            listOf(
                Group("criteria"),
                Group("water"),
                Entry("check", Words("[\"sh\", \"-c\", \"pour\"]")),
                Entry("kind", Words("plan")),
                Entry("needs", Chips(listOf("reading"))),
                Entry("touches", Chips(listOf("a/**", "b/**"))),
                Entry("size", Words("160")),
                Entry("done", Words("true")),
                Entry("list", Words("[")),
                Entry("none", Words("[]")),
                Entry("two", Words("\"a\" \"b\"")),
                Entry("path", Words("\"a\\\\b\"")),
                Entry("mixed", Words("[\"a\", 1]")),
                Raw("# a comment"),
                Raw("\"fern\","),
            ),
            specLines(lines),
        )
    }

    private fun SpecValue.text(): String =
        when (this) {
            is Words -> text
            is Chips -> items.joinToString(" ")
        }

    private fun SpecLine.text(): String =
        when (this) {
            is Group -> name
            is Entry -> "$key ${value.text()}"
            is Raw -> text
        }

    private fun String.kept(): String = filter { it.isLetterOrDigit() }

    @Test
    public fun nothingOfAFenceIsLost() {
        val random = Random(1)
        repeat(200) {
            val fence = List(random.nextInt(1, 60)) { pieces.random(random) }.joinToString("")
            val shown = specLines(fence).orEmpty().joinToString(" ") { line -> line.text() }

            assertEquals(fence, fence.kept(), shown.kept())
        }
    }

    @Test
    public fun aHugeSpecIsShownAsCode() {
        assertTrue(specLines(List(500) { "a = 1" }.joinToString("\n")) != null)
        assertNull(specLines(List(501) { "a = 1" }.joinToString("\n")))
    }

    @Test
    public fun aLongListIsReadWhole() {
        val list = List(20_000) { "\"a\"" }.joinToString(", ", "k = [", "]")

        val entry = specLines(list)?.single()

        assertEquals(Entry("k", Chips(List(20_000) { "a" })), entry)
    }
}
