package io.github.kakilangit.hausmeister.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.kakilangit.hausmeister.android.ui.theme.HausmeisterTheme

public class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { HausmeisterTheme { EmptyScreen() } }
    }
}

@Composable
internal fun EmptyScreen() {
    Scaffold { insets ->
        Box(Modifier.fillMaxSize().padding(insets))
    }
}
