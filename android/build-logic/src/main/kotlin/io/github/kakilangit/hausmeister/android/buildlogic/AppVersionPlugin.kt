package io.github.kakilangit.hausmeister.android.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project

/** Does nothing when applied: a build script applies it to be able to call [appVersion]. */
public class AppVersionPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = Unit
}
