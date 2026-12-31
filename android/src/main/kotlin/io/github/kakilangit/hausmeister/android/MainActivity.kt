package io.github.kakilangit.hausmeister.android

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.kakilangit.hausmeister.android.items.MachineScreens
import io.github.kakilangit.hausmeister.android.items.Notices
import io.github.kakilangit.hausmeister.android.keep.deviceKeyStore
import io.github.kakilangit.hausmeister.android.keep.secretStore
import io.github.kakilangit.hausmeister.android.net.AndroidTransport
import io.github.kakilangit.hausmeister.android.notify.Taps
import io.github.kakilangit.hausmeister.android.notify.askToNotify
import io.github.kakilangit.hausmeister.android.notify.watch
import io.github.kakilangit.hausmeister.android.pairing.PairingRoute
import io.github.kakilangit.hausmeister.android.pairing.PairingViewModel
import io.github.kakilangit.hausmeister.android.sign.PromptSigner
import io.github.kakilangit.hausmeister.android.sign.Signing
import io.github.kakilangit.hausmeister.android.ui.theme.HausmeisterTheme

public class MainActivity : ComponentActivity() {
    private val pairing: PairingViewModel by viewModels { pairingFactory(applicationContext) }

    // The application's context, because a view model may hold this longer than the activity lives.
    private val signer by lazy { PromptSigner(deviceKeyStore(applicationContext), applicationContext) }

    // A tapped notification, until the screens have opened what it leads to.
    private var taps = Taps(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        taps = Taps(savedInstanceState).apply { arrived(intent) }
        enableEdgeToEdge()
        setContent {
            HausmeisterTheme {
                PairingRoute(pairing) { footer ->
                    val machine = pairing.machine ?: return@PairingRoute EmptyScreen()
                    val owner = LocalViewModelStoreOwner provides machine
                    val signing = Signing(machine.link, machine.transport, machine.device, signer)
                    val notices = Notices(askToNotify(), taps.waiting, taps::taken)
                    CompositionLocalProvider(owner) { MachineScreens(machine.api, signing, notices, footer) }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Kept, so that an activity recreated before the tap is opened still has it.
        setIntent(intent)
        taps.arrived(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        taps.save(outState)
    }
}

private fun pairingFactory(context: Context): ViewModelProvider.Factory =
    viewModelFactory {
        initializer {
            PairingViewModel(secretStore(context), deviceKeyStore(context), AndroidTransport()) { watch(context, it) }
        }
    }

@Composable
internal fun EmptyScreen() {
    Scaffold { insets ->
        Box(Modifier.fillMaxSize().padding(insets))
    }
}
