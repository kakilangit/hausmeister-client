import io.github.kakilangit.hausmeister.core.CommandAction
import io.github.kakilangit.hausmeister.core.InterfaceJson
import io.github.kakilangit.hausmeister.core.Order
import io.github.kakilangit.hausmeister.core.message
import io.github.kakilangit.hausmeister.core.visible
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val LAST_SWEPT = 0xE007F

// The README's list, written again so that a range dropped from `visible` is noticed.
private val hidden =
    listOf(
        0x00..0x08,
        0x0B..0x1F,
        0x7F..0x9F,
        0xAD..0xAD,
        0x061C..0x061C,
        0x180E..0x180E,
        0x200B..0x200F,
        0x2028..0x202E,
        0x2060..0x2064,
        0x2066..0x206F,
        0xFEFF..0xFEFF,
        0xFFF9..0xFFFB,
        0xE0000..LAST_SWEPT,
    )

class ContractVectorsTest {
    private val vectors: JsonObject =
        InterfaceJson
            .parseToJsonElement(File(assertNotNull(System.getProperty("contract.vectors"))).readText())
            .jsonObject

    @Test
    fun everyMessageVector() {
        cases("message").forEach { case ->
            fun field(name: String) = case.getValue(name).jsonPrimitive.content
            val order =
                Order(
                    device = field("device"),
                    action = InterfaceJson.decodeFromJsonElement<CommandAction>(case.getValue("action")),
                    target = field("target"),
                    digest = field("digest"),
                    nonce = field("nonce"),
                    expires = field("expires").toULong(),
                    text = field("text"),
                )
            assertEquals(field("expected"), message(order))
        }
    }

    @Test
    fun everyVisibleVector() {
        cases("visible").forEach { case ->
            val text = case.getValue("text").jsonPrimitive.content
            assertEquals(case.getValue("expected").jsonPrimitive.content, visible(text))
        }
    }

    @Test
    fun nothingHiddenSurvives() {
        (0..LAST_SWEPT).forEach { point ->
            val text = String(Character.toChars(point))
            val expected = if (hidden.any { point in it }) "<U+%04X>".format(point) else text
            assertEquals(expected, visible(text), "code point $point")
        }
    }

    private fun cases(name: String): List<JsonObject> {
        val cases = vectors.getValue(name).jsonArray.map { it.jsonObject }
        assertTrue(cases.isNotEmpty(), "no $name vectors")
        return cases
    }
}
