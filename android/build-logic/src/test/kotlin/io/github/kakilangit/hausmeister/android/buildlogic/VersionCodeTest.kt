package io.github.kakilangit.hausmeister.android.buildlogic

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class VersionCodeTest {
    @Test
    fun `the code is major, minor and patch in thousands`() {
        assertEquals(AppVersion.Read("0.0.0", 0), appVersion("0.0.0\n"))
        assertEquals(AppVersion.Read("1.2.3", 1_002_003), appVersion("1.2.3\n"))
        assertEquals(AppVersion.Read("12.34.56", 12_034_056), appVersion("12.34.56"))
    }

    @Test
    fun `the largest version still fits what Android allows`() {
        assertEquals(AppVersion.Read("2099.999.999", 2_099_999_999), appVersion("2099.999.999"))
    }

    @Test
    fun `a bad version file is refused`() {
        val bad =
            listOf(
                null,
                "",
                "1.2",
                "1.2.3.4",
                "v1.2.3",
                "1.2.3-rc.1",
                "01.2.3",
                "1.-2.3",
                "1.1000.0",
                "1.0.1000",
                "2100.0.0",
                "99999999999.0.0",
                "1.2.3\n4.5.6\n",
                "1".repeat(10_000),
            )
        bad.forEach { assertIs<AppVersion.Refused>(appVersion(it), "accepted: ${it?.take(40)}") }
    }
}
