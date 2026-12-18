package dev.rustrunner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import dev.rustrunner.ui.MainScreen
import dev.rustrunner.ui.MainViewModel
import dev.rustrunner.ui.theme.RustRunnerTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RustRunnerTheme {
                MainScreen(vm)
            }
        }
    }
}
