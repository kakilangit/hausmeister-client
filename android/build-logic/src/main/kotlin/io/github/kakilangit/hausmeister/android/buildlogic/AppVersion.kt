package io.github.kakilangit.hausmeister.android.buildlogic

public sealed interface AppVersion {
    public data class Read(
        public val name: String,
        public val code: Int,
    ) : AppVersion

    public data class Refused(
        public val reason: String,
    ) : AppVersion
}

private const val LONGEST_TEXT = 32

// Android refuses a code above 2 100 000 000.
private const val LARGEST_MAJOR = 2099
private const val MAJOR_STEP = 1_000_000
private const val MINOR_STEP = 1_000
private val release = Regex("""(0|[1-9]\d{0,3})\.(0|[1-9]\d{0,2})\.(0|[1-9]\d{0,2})""")

/** The app's version from the text of `version.txt`; `null` is a missing file. */
public fun appVersion(text: String?): AppVersion =
    when {
        text == null -> AppVersion.Refused("there is no version file")
        text.length > LONGEST_TEXT -> AppVersion.Refused("the version file is longer than $LONGEST_TEXT characters")
        else -> parse(text.trim())
    }

private fun parse(name: String): AppVersion {
    val match =
        release.matchEntire(name)
            ?: return AppVersion.Refused("'$name' is not major.minor.patch, minor and patch up to 999")
    val (major, minor, patch) = match.destructured.toList().map(String::toInt)
    return if (major > LARGEST_MAJOR) {
        AppVersion.Refused("the major version of '$name' is above $LARGEST_MAJOR")
    } else {
        AppVersion.Read(name, major * MAJOR_STEP + minor * MINOR_STEP + patch)
    }
}
