package com.morpho

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.morpho.core.startup.MorphoStartup
import com.morpho.ui.theme.MorphoTheme

/**
 * A second screen that shows the same saved layout, so the cost of opening a screen that is
 * already open elsewhere in the process can be measured on its own.
 *
 * First open in a process: the saved bytes are read and their plan compiled. Every later open,
 * here or in the main screen, attaches views straight from that plan with no read and no parse.
 * The time from onCreate to the first drawn frame is logged under the second-open span.
 */
class SecondActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val openAt = SystemClock.uptimeMillis()
        super.onCreate(savedInstanceState)
        MorphoStartup.mark("second-open-create")
        setContent {
            MorphoTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    LayoutDemo(
                        modifier = Modifier.padding(innerPadding),
                        onContentReady = { MorphoStartup.span("second-open", openAt) },
                    )
                }
            }
        }
    }
}
