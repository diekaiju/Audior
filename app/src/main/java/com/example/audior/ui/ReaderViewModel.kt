package com.example.audior.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audior.data.DocumentMetadata
import com.example.audior.data.DocumentRepository
import com.example.audior.pdf.PageData
import com.example.audior.pdf.PdfExtractor
import com.example.audior.tts.AndroidTtsEngine
import com.example.audior.tts.PlaybackState
import com.example.audior.tts.VoiceEngine
import com.example.audior.tts.VoiceOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ReaderTheme {
    LIGHT,
    DARK,
    SEPIA,
    EYE_CARE
}

class ReaderViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = DocumentRepository(application)
    
    // UI state flows
    private val _documents = MutableStateFlow<List<DocumentMetadata>>(emptyList())
    val documents = _documents.asStateFlow()

    private val _currentDoc = MutableStateFlow<DocumentMetadata?>(null)
    val currentDoc = _currentDoc.asStateFlow()

    private val _pages = MutableStateFlow<List<PageData>>(emptyList())
    val pages = _pages.asStateFlow()

    private val _currentPageIndex = MutableStateFlow(0) // 0-based
    val currentPageIndex = _currentPageIndex.asStateFlow()

    private val _currentSentenceIndex = MutableStateFlow(0)
    val currentSentenceIndex = _currentSentenceIndex.asStateFlow()

    private val _isLoadingText = MutableStateFlow(false)
    val isLoadingText = _isLoadingText.asStateFlow()

    // Configurable settings
    private val _textSize = MutableStateFlow(18f) // sp
    val textSize = _textSize.asStateFlow()

    private val _theme = MutableStateFlow(ReaderTheme.LIGHT)
    val theme = _theme.asStateFlow()

    private val _speechRate = MutableStateFlow(1.0f)
    val speechRate = _speechRate.asStateFlow()

    // TTS engine integration
    private var ttsEngine: VoiceEngine? = null

    val isTtsReady: StateFlow<Boolean> get() = ttsEngine?.isReady ?: MutableStateFlow(false)
    val voices: StateFlow<List<VoiceOption>> get() = ttsEngine?.voices ?: MutableStateFlow(emptyList())
    val selectedVoice: StateFlow<VoiceOption?> get() = ttsEngine?.currentVoice ?: MutableStateFlow(null)
    val playbackState: StateFlow<PlaybackState> get() = ttsEngine?.playbackState ?: MutableStateFlow(PlaybackState.IDLE)
    val currentWordRange: StateFlow<Pair<Int, Int>?> get() = ttsEngine?.currentWordRange ?: MutableStateFlow(null)

    init {
        loadDocuments()
        setupTtsEngine()
    }

    private fun setupTtsEngine() {
        ttsEngine = AndroidTtsEngine(getApplication()) { utteranceId ->
            // Triggered on sentence finished
            viewModelScope.launch {
                handleSentenceFinished()
            }
        }
    }

    fun loadDocuments() {
        viewModelScope.launch {
            _documents.value = repository.getDocuments()
        }
    }

    fun importPdf(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val doc = repository.addDocument(uri, getApplication())
            if (doc != null) {
                loadDocuments()
            }
        }
    }

    fun deleteDocument(id: String) {
        viewModelScope.launch {
            repository.deleteDocument(id)
            if (_currentDoc.value?.id == id) {
                stopPlayback()
                _currentDoc.value = null
                _pages.value = emptyList()
            }
            loadDocuments()
        }
    }

    fun selectDocument(doc: DocumentMetadata) {
        _currentDoc.value = doc
        _currentPageIndex.value = (doc.lastReadPage - 1).coerceAtLeast(0)
        _currentSentenceIndex.value = doc.lastReadSentence

        // Extract PDF pages
        viewModelScope.launch {
            _isLoadingText.value = true
            val uri = Uri.parse(doc.uriString)
            
            // Extract text in background IO thread
            val extractedPages = withContext(Dispatchers.IO) {
                PdfExtractor.extractTextFromUri(getApplication(), uri)
            }
            
            _pages.value = extractedPages
            _isLoadingText.value = false

            // Validate that stored progress falls within range
            if (extractedPages.isNotEmpty()) {
                val pageIdx = _currentPageIndex.value.coerceIn(0, extractedPages.size - 1)
                _currentPageIndex.value = pageIdx
                val sentenceCount = extractedPages[pageIdx].sentences.size
                if (sentenceCount > 0) {
                    _currentSentenceIndex.value = _currentSentenceIndex.value.coerceIn(0, sentenceCount - 1)
                } else {
                    _currentSentenceIndex.value = 0
                }
            }
        }
    }

    // Playback control functions
    fun togglePlayback() {
        val engine = ttsEngine ?: return
        val currentList = _pages.value
        if (currentList.isEmpty()) return

        if (engine.playbackState.value == PlaybackState.PLAYING) {
            engine.stop()
        } else {
            speakCurrentSentence()
        }
    }

    fun stopPlayback() {
        ttsEngine?.stop()
    }

    private fun speakCurrentSentence() {
        val engine = ttsEngine ?: return
        val currentList = _pages.value
        if (currentList.isEmpty()) return

        val pageIdx = _currentPageIndex.value
        if (pageIdx !in currentList.indices) return

        val page = currentList[pageIdx]
        val sentenceIdx = _currentSentenceIndex.value
        if (sentenceIdx !in page.sentences.indices) {
            // Move to next page if possible
            if (pageIdx + 1 < currentList.size) {
                _currentPageIndex.value = pageIdx + 1
                _currentSentenceIndex.value = 0
                speakCurrentSentence()
            } else {
                engine.stop()
            }
            return
        }

        val textToSpeak = page.sentences[sentenceIdx]
        engine.speak(textToSpeak, "sentence_${pageIdx}_${sentenceIdx}")
        saveReadingProgress()
    }

    private fun handleSentenceFinished() {
        val pageIdx = _currentPageIndex.value
        val pageList = _pages.value
        if (pageIdx !in pageList.indices) return

        val page = pageList[pageIdx]
        val nextSentenceIdx = _currentSentenceIndex.value + 1

        if (nextSentenceIdx < page.sentences.size) {
            _currentSentenceIndex.value = nextSentenceIdx
            speakCurrentSentence()
        } else {
            // Next Page
            if (pageIdx + 1 < pageList.size) {
                _currentPageIndex.value = pageIdx + 1
                _currentSentenceIndex.value = 0
                speakCurrentSentence()
            } else {
                // Done reading PDF
                ttsEngine?.stop()
            }
        }
    }

    fun skipForward() {
        val pageList = _pages.value
        if (pageList.isEmpty()) return

        ttsEngine?.stop()
        val pageIdx = _currentPageIndex.value
        val page = pageList[pageIdx]
        val nextSentenceIdx = _currentSentenceIndex.value + 1

        if (nextSentenceIdx < page.sentences.size) {
            _currentSentenceIndex.value = nextSentenceIdx
        } else {
            if (pageIdx + 1 < pageList.size) {
                _currentPageIndex.value = pageIdx + 1
                _currentSentenceIndex.value = 0
            }
        }
        speakCurrentSentence()
    }

    fun skipBackward() {
        val pageList = _pages.value
        if (pageList.isEmpty()) return

        ttsEngine?.stop()
        val pageIdx = _currentPageIndex.value
        val page = pageList[pageIdx]
        val prevSentenceIdx = _currentSentenceIndex.value - 1

        if (prevSentenceIdx >= 0) {
            _currentSentenceIndex.value = prevSentenceIdx
        } else {
            if (pageIdx - 1 >= 0) {
                _currentPageIndex.value = pageIdx - 1
                // Go to last sentence of previous page
                _currentSentenceIndex.value = (pageList[pageIdx - 1].sentences.size - 1).coerceAtLeast(0)
            }
        }
        speakCurrentSentence()
    }

    fun setSpeechRate(rate: Float) {
        _speechRate.value = rate
        ttsEngine?.setSpeed(rate)
    }

    fun setVoice(voice: VoiceOption) {
        ttsEngine?.setVoice(voice)
    }

    // UI Configuration functions
    fun setTextSize(size: Float) {
        _textSize.value = size.coerceIn(12f, 36f)
    }

    fun setTheme(newTheme: ReaderTheme) {
        _theme.value = newTheme
    }

    fun closeReader() {
        stopPlayback()
        _currentDoc.value = null
        _pages.value = emptyList()
    }

    private fun saveReadingProgress() {
        val doc = _currentDoc.value ?: return
        viewModelScope.launch {
            repository.updateProgress(
                id = doc.id,
                page = _currentPageIndex.value + 1, // Store 1-based index
                sentence = _currentSentenceIndex.value
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        ttsEngine?.release()
    }
}
