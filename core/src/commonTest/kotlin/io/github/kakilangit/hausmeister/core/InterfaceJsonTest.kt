package io.github.kakilangit.hausmeister.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InterfaceJsonTest {
    // A newer server must stay readable: what it adds is ignored, and a new kind is still shown.
    @Test
    fun unknownKindAndFieldAreRead() {
        val item =
            InterfaceJson.decodeFromString<Item>(
                """
                {"id":"plan:p1","kind":"a-new-kind","what":"Something new","title":"Add a flag",
                 "project":"play","detail":"","added-later":{"nested":[1]}}
                """,
            )

        assertEquals(ItemKind.Unknown, item.kind)
        assertEquals("Something new", item.what)
        assertEquals("Add a flag", item.title)
        assertNull(item.plan)
    }

    // Every word the client knows reads back as the kind that wrote it.
    @Test
    fun knownKindsRoundTrip() {
        ItemKind.entries.forEach { kind ->
            assertEquals(kind, InterfaceJson.decodeFromString<ItemKind>(InterfaceJson.encodeToString(kind)))
        }
    }
}
