package com.morpho

import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.morpho.api.Morpho
import com.morpho.ui.theme.MorphoTheme
import java.io.ByteArrayInputStream

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        Morpho.initialize(this)
        
        setContent {
            MorphoTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    SpeedBenchmark(
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Composable
fun SpeedBenchmark(modifier: Modifier = Modifier) {
    var resultText by remember { mutableStateOf("") }
    val context = LocalContext.current
    
    val json = """
    {
        "version": 1,
        "root": {
            "type": "LinearLayout",
            "attributes": {"orientation": "vertical"},
            "children": [
                {"type": "TextView", "attributes": {"text": "Test 1"}},
                {"type": "TextView", "attributes": {"text": "Test 2"}},
                {"type": "TextView", "attributes": {"text": "Test 3"}}
            ]
        }
    }
    """.trimIndent()
    
    Button(onClick = {
        resultText = "Running..."
        val container = LinearLayout(context)
        Morpho.inflateAsync(
            container = container,
            inputStream = ByteArrayInputStream(json.toByteArray()),
            cacheKey = "benchmark",
            onError = { resultText = "Failed: ${it.message}" }
        ) { view ->
            resultText = "Done!"
        }
    }) {
        Text(resultText.ifEmpty { "Run Benchmark" })
    }
}