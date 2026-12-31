package io.github.kakilangit.hausmeister.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private val pin = "0123456789abcdef".repeat(4)

class LinkTest {
    @Test
    fun readsAPinnedLink() {
        val link = assertNotNull(Link.parse("https://machine.example:8443/#s3cret~$pin"))
        assertEquals("s3cret", link.token)
        assertEquals(pin, link.pin)
        assertEquals("https://machine.example:8443/#s3cret~$pin", link.address())
        assertFalse("s3cret" in link.toString())
    }

    @Test
    fun anUnpinnedLinkLeavesTrustToTheSystem() {
        val link = assertNotNull(Link.parse("https://machine.example/#s3cret"))
        assertNull(link.pin)
        assertEquals("https://machine.example/#s3cret", link.address())
    }

    @Test
    fun refusesABrokenPin() {
        listOf(
            "t~abc",
            "t~",
            "~$pin",
            "t~$pin~$pin",
            "t~~$pin",
            "t~${pin}0",
            "t~${pin.drop(1)}",
            "t~${pin.uppercase()}",
            "t~${pin.drop(1)}g",
        ).forEach { assertNull(Link.parse("https://machine.example/#$it"), it) }
    }

    @Test
    fun theAddressOfTheDashboardIsTaken() {
        val link = assertNotNull(Link.parse("https://machine.example/#s3cret_-A"))
        assertEquals("https://machine.example", link.base)
        assertEquals("s3cret_-A", link.token)
    }

    @Test
    fun aPortAndAnIpv6HostAreKept() {
        assertEquals("https://machine.example:8443", Link.parse("https://machine.example:8443/#t")?.base)
        assertEquals("https://[fd00::1]:8443", Link.parse("https://[fd00::1]:8443/#t")?.base)
    }

    @Test
    fun whiteSpaceAroundAPastedAddressIsDropped() {
        assertEquals("t", Link.parse("  https://machine.example/#t\n")?.token)
    }

    @Test
    fun anythingElseIsRefused() {
        listOf(
            "",
            "http://machine.example/#t",
            "machine.example/#t",
            "https://machine.example/",
            "https://machine.example/#",
            "https://machine.example#t",
            "https://machine.example/path#t",
            "https://machine.example/?q=1#t",
            "https://user@machine.example/#t",
            "https://user:pass@machine.example/#t",
            "https:///#t",
            "https://machine.example:/#t",
            "https://machine.example:0/#t",
            "https://machine.example:65536/#t",
            "https://machine example/#t",
            "https://machine.example/#a b",
            "https://machine.example/#a\nb",
            "https://machine.example/#t\u00e9",
            "https://machine.example/#" + "a".repeat(4096),
        ).forEach { assertNull(Link.parse(it), it) }
    }

    @Test
    fun theTokenIsNotPrinted() {
        val link = assertNotNull(Link.parse("https://machine.example/#s3cret"))
        assertFalse("s3cret" in link.toString())
    }
}
