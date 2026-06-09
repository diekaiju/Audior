package com.example.audior

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import com.example.audior.pdf.PdfExtractor
import com.example.audior.ui.HomeScreen
import com.example.audior.ui.ReaderScreen
import com.example.audior.ui.ReaderViewModel
import com.example.audior.ui.theme.AudiorTheme

class MainActivity : ComponentActivity() {
    private lateinit var viewModel: ReaderViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Initialize PDFBox resource loader
        PdfExtractor.init(applicationContext)

        // Instantiate ReaderViewModel
        viewModel = ViewModelProvider(this)[ReaderViewModel::class.java]

        enableEdgeToEdge()
        setContent {
            AudiorTheme {
                val currentDoc by viewModel.currentDoc.collectAsState()

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    if (currentDoc == null) {
                        HomeScreen(
                            viewModel = viewModel,
                            onDocumentSelected = { doc ->
                                viewModel.selectDocument(doc)
                            },
                            modifier = Modifier.padding(innerPadding)
                        )
                    } else {
                        ReaderScreen(
                            viewModel = viewModel,
                            onBack = {
                                viewModel.closeReader()
                            },
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                }
            }
        }
    }
}