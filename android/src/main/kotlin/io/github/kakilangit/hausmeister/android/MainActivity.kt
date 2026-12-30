package io.github.kakilangit.hausmeister.android

import android.content.Context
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
import io.github.kakilangit.hausmeister.android.keep.deviceKeyStore
import io.github.kakilangit.hausmeister.android.keep.secretStore
import io.github.kakilangit.hausmeister.android.net.AndroidTransport
import io.github.kakilangit.hausmeister.android.pairing.PairingRoute
import io.github.kakilangit.hausmeister.android.pairing.PairingViewModel
import io.github.kakilangit.hausmeister.android.sign.PromptSigner
import io.github.kakilangit.hausmeister.android.sign.Signing
import io.github.kakilangit.hausmeister.android.ui.theme.HausmeisterTheme

public class MainActivity : ComponentActivity() {
    private val pairing: PairingViewModel by viewModels { pairingFactory(applicationContext) }

    // The application's context, because a view model may hold this longer than the activity lives.
    private val signer by lazy { PromptSigner(deviceKeyStore(applicationContext), applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HausmeisterTheme {
                PairingRoute(pairing) { footer ->
                    val machine = pairing.machine ?: return@PairingRoute EmptyScreen()
                    val owner = LocalViewModelStoreOwner provides machine
                    val signing = Signing(machine.link, machine.transport, machine.device, signer)
                    CompositionLocalProvider(owner) { MachineScreens(machine.api, signing, footer) }
                }
            }
        }
    }
}

private fun pairingFactory(context: Context): ViewModelProvider.Factory =
    viewModelFactory {
        initializer { PairingViewModel(secretStore(context), deviceKeyStore(context), AndroidTransport()) }
    }

@Composable
internal fun EmptyScreen() {
    Scaffold { insets ->
        Box(Modifier.fillMaxSize().padding(insets))
    }
}
