package io.github.kakilangit.hausmeister.android

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.kakilangit.hausmeister.android.ui.theme.HausmeisterTheme
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/**
 * Writes the picture of [content] to `build/screenshots` and returns it. It is drawn without the
 * platform's renderer, which now and then draws nothing once a test JVM has taken a few pictures.
 */
internal fun capture(
    name: String,
    content: @Composable () -> Unit,
): Bitmap {
    val app = RuntimeEnvironment.getApplication()
    shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
    Robolectric.buildActivity(ComponentActivity::class.java).use { controller ->
        val activity = controller.setup().get()
        activity.setContent { HausmeisterTheme { content() } }
        shadowOf(Looper.getMainLooper()).idle()
        val view = activity.window.decorView
        val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(picture))
        picture.captureRoboImage("build/screenshots/$name.png")
        return picture
    }
}
