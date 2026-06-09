package com.example.audior.pdf

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.InputStream

data class PageData(
    val pageIndex: Int, // 1-based index
    val rawText: String,
    val sentences: List<String>
)

object PdfExtractor {
    private var isInitialized = false

    fun init(context: Context) {
        if (!isInitialized) {
            PDFBoxResourceLoader.init(context.applicationContext)
            isInitialized = true
        }
    }

    fun extractTextFromUri(context: Context, uri: Uri): List<PageData> {
        init(context)
        val pages = mutableListOf<PageData>()
        var inputStream: InputStream? = null
        var document: PDDocument? = null
        try {
            inputStream = context.contentResolver.openInputStream(uri)
            if (inputStream != null) {
                document = PDDocument.load(inputStream)
                val totalPages = document.numberOfPages
                val stripper = PDFTextStripper()
                for (pageIndex in 1..totalPages) {
                    stripper.startPage = pageIndex
                    stripper.endPage = pageIndex
                    val pageText = stripper.getText(document) ?: ""
                    
                    // Clean and segment page text into sentences
                    val sentences = segmentTextIntoSentences(pageText)
                    pages.add(
                        PageData(
                            pageIndex = pageIndex,
                            rawText = pageText,
                            sentences = sentences
                        )
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            try {
                document?.close()
                inputStream?.close()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return pages
    }

    /**
     * Splits text into clean sentences, avoiding false positives on common abbreviations.
     */
    fun segmentTextIntoSentences(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        
        // Basic cleanup: remove extra whitespaces and standardize line endings
        val cleanedText = text.replace(Regex("\\s+"), " ").trim()
        
        // Regex pattern to split sentences while trying to avoid breaking at common abbreviations
        // Splits on . ! ? followed by space and capital letter, but checks negative lookbehind for abbreviations
        val abbreviations = listOf("Mr", "Mrs", "Dr", "Prof", "Sr", "Jr", "vs", "etc", "eg", "ie", "St", "a.m", "p.m")
        val pattern = abbreviations.joinToString(prefix = "(?<!\\b", postfix = ")\\b") { it }
        val finalRegex = Regex("(?<=[.!?])\\s+(?=[A-Z0-9])|(?<=$pattern[.!?])\\s+")
        
        return cleanedText.split(finalRegex)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }
}
