package io.github.kakilangit.hausmeister.android.pairing

import android.Manifest
import android.content.pm.PackageManager
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
public class PairingPermissionTest {
    /**
     * A permission the manifest does not declare is denied without asking, so no phone could pair.
     * The declaration is in `src/main/AndroidManifest.xml`, beside `INTERNET`.
     */
    @Test
    public fun theLocalNetworkAccessAskedForBeforePairingIsDeclared() {
        val app = RuntimeEnvironment.getApplication()
        val flags = PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
        val declared =
            app.packageManager
                .getPackageInfo(app.packageName, flags)
                .requestedPermissions
                .orEmpty()

        assertTrue(Manifest.permission.ACCESS_LOCAL_NETWORK in declared)
    }
}
