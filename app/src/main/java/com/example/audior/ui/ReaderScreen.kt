package com.example.audior.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audior.tts.PlaybackState
import com.example.audior.tts.VoiceOption

// Theme configuration helper
class ReaderColorPalette(
    val backgroundColor: Color,
    val textColor: Color,
    val unreadTextColor: Color,
    val sentenceHighlightColor: Color,
    val wordHighlightColor: Color,
    val surfaceColor: Color,
    val appBarColor: Color,
    val accentColor: Color
) {
    companion object {
        fun getPalette(theme: ReaderTheme): ReaderColorPalette {
            return when (theme) {
                ReaderTheme.LIGHT -> ReaderColorPalette(
                    backgroundColor = Color(0xFFF8FAFC), // Slate 50
                    textColor = Color(0xFF0F172A),       // Slate 900
                    unreadTextColor = Color(0xFF64748B), // Slate 500
                    sentenceHighlightColor = Color(0xFFE0F2FE), // Light sky blue
                    wordHighlightColor = Color(0xFFFDE047),     // Bright gold yellow
                    surfaceColor = Color.White,
                    appBarColor = Color(0xFFF1F5F9),
                    accentColor = Color(0xFF0284C7)
                )
                ReaderTheme.DARK -> ReaderColorPalette(
                    backgroundColor = Color(0xFF090D16),  // Dark space
                    textColor = Color(0xFFF8FAFC),        // Off-white
                    unreadTextColor = Color(0xFF64748B),  // Slate gray
                    sentenceHighlightColor = Color(0xFF1E293B), // Deep slate card
                    wordHighlightColor = Color(0xFF0D9488),     // Premium Teal glow
                    surfaceColor = Color(0xFF151C2C),
                    appBarColor = Color(0xFF0D1321),
                    accentColor = Color(0xFF38BDF8)
                )
                ReaderTheme.SEPIA -> ReaderColorPalette(
                    backgroundColor = Color(0xFFF7F2EB),  // Warm cream
                    textColor = Color(0xFF3D302B),        // Coffee brown
                    unreadTextColor = Color(0xFF8C7B76),  // Warm taupe
                    sentenceHighlightColor = Color(0xFFEADFD4), // Darker sand sepia
                    wordHighlightColor = Color(0xFFE29578),     // Terracotta peach
                    surfaceColor = Color(0xFFFAF7F2),
                    appBarColor = Color(0xFFEADFD4),
                    accentColor = Color(0xFFC87A53)
                )
                ReaderTheme.EYE_CARE -> ReaderColorPalette(
                    backgroundColor = Color(0xFFEDF6EE), // Soft green sage
                    textColor = Color(0xFF16321F),       // Deep forest green
                    unreadTextColor = Color(0xFF5F7C69), // Slate green
                    sentenceHighlightColor = Color(0xFFD4E9D8), // Minty highlight
                    wordHighlightColor = Color(0xFF4ADE80),     // Lime green
                    surfaceColor = Color(0xFFF4FAF5),
                    appBarColor = Color(0xFFDCEFE1),
                    accentColor = Color(0xFF15803D)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentDoc by viewModel.currentDoc.collectAsState()
    val pages by viewModel.pages.collectAsState()
    val currentPageIndex by viewModel.currentPageIndex.collectAsState()
    val currentSentenceIndex by viewModel.currentSentenceIndex.collectAsState()
    val isLoadingText by viewModel.isLoadingText.collectAsState()
    
    val theme by viewModel.theme.collectAsState()
    val textSize by viewModel.textSize.collectAsState()
    val speechRate by viewModel.speechRate.collectAsState()
    
    val playbackState by viewModel.playbackState.collectAsState()
    val currentWordRange by viewModel.currentWordRange.collectAsState()
    val voices by viewModel.voices.collectAsState()
    val selectedVoice by viewModel.selectedVoice.collectAsState()

    val palette = remember(theme) { ReaderColorPalette.getPalette(theme) }
    val listState = rememberLazyListState()

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showVoicesSheet by remember { mutableStateOf(false) }

    LaunchedEffect(currentSentenceIndex, currentPageIndex) {
        if (pages.isNotEmpty() && currentPageIndex in pages.indices) {
            val sentenceCount = pages[currentPageIndex].sentences.size
            if (currentSentenceIndex in 0 until sentenceCount) {
                listState.animateScrollToItem(currentSentenceIndex)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = currentDoc?.title ?: "Reading PDF",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.closeReader()
                        onBack()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = palette.textColor
                        )
                    }
                },
                actions = {
                    // Modern Voice Button
                    IconButton(onClick = { showVoicesSheet = true }) {
                        Text("🗣️", fontSize = 20.sp)
                    }
                    IconButton(onClick = { showSettingsSheet = true }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = palette.textColor
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.appBarColor
                )
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.backgroundColor)
                .padding(innerPadding)
        ) {
            if (isLoadingText) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = palette.accentColor)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Preparing voice layout...",
                        color = palette.unreadTextColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else if (pages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "No text",
                        tint = palette.unreadTextColor,
                        modifier = Modifier.size(54.dp)
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = "Empty Document Layout",
                        color = palette.textColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "We couldn't extract text from this PDF file. Make sure it isn't password protected or empty.",
                        color = palette.unreadTextColor,
                        textAlign = TextAlign.Center,
                        fontSize = 14.sp
                    )
                }
            } else {
                val currentPage = pages[currentPageIndex]

                Column(
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Reflowable scrollable text view with custom styling
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        itemsIndexed(currentPage.sentences) { index, sentence ->
                            val isActive = index == currentSentenceIndex
                            
                            val textString = if (isActive) {
                                buildAnnotatedString {
                                    val range = currentWordRange
                                    if (range != null && range.first in sentence.indices && range.second <= sentence.length) {
                                        withStyle(style = SpanStyle(background = palette.sentenceHighlightColor)) {
                                            append(sentence.substring(0, range.first))
                                        }
                                        withStyle(
                                            style = SpanStyle(
                                                background = palette.wordHighlightColor,
                                                fontWeight = FontWeight.Bold,
                                                color = if (theme == ReaderTheme.LIGHT) Color.Black else Color.White
                                            )
                                        ) {
                                            append(sentence.substring(range.first, range.second))
                                        }
                                        withStyle(style = SpanStyle(background = palette.sentenceHighlightColor)) {
                                            append(sentence.substring(range.second))
                                        }
                                    } else {
                                        withStyle(style = SpanStyle(background = palette.sentenceHighlightColor)) {
                                            append(sentence)
                                        }
                                    }
                                }
                            } else {
                                AnnotatedString(sentence)
                            }

                            Text(
                                text = textString,
                                fontSize = textSize.sp,
                                lineHeight = (textSize * 1.6).sp,
                                color = if (isActive) palette.textColor else palette.unreadTextColor,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        viewModel.stopPlayback()
                                        // Update sentence selection and play
                                        viewModel.togglePlayback()
                                    }
                                    .padding(vertical = 6.dp, horizontal = 10.dp)
                            )
                        }
                    }

                    // Glassmorphic playback deck
                    BottomPlaybackDeck(
                        currentPageIndex = currentPageIndex,
                        totalPages = pages.size,
                        playbackState = playbackState,
                        speechRate = speechRate,
                        palette = palette,
                        theme = theme,
                        onPrevPage = {
                            if (currentPageIndex > 0) {
                                viewModel.stopPlayback()
                                viewModel.selectDocument(currentDoc!!.copy(lastReadPage = currentPageIndex))
                            }
                        },
                        onNextPage = {
                            if (currentPageIndex + 1 < pages.size) {
                                viewModel.stopPlayback()
                                viewModel.selectDocument(currentDoc!!.copy(lastReadPage = currentPageIndex + 2))
                            }
                        },
                        onSkipBackward = { viewModel.skipBackward() },
                        onPlayPause = { viewModel.togglePlayback() },
                        onSkipForward = { viewModel.skipForward() },
                        onSpeedChange = { viewModel.setSpeechRate(it) }
                    )
                }
            }

            // Bottom Sheets
            if (showSettingsSheet) {
                ModalBottomSheet(
                    onDismissRequest = { showSettingsSheet = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    containerColor = palette.surfaceColor
                ) {
                    SettingsBottomSheetContent(
                        textSize = textSize,
                        onTextSizeChange = { viewModel.setTextSize(it) },
                        selectedTheme = theme,
                        onThemeSelect = { viewModel.setTheme(it) },
                        palette = palette
                    )
                }
            }

            if (showVoicesSheet) {
                ModalBottomSheet(
                    onDismissRequest = { showVoicesSheet = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    containerColor = palette.surfaceColor
                ) {
                    VoicesBottomSheetContent(
                        voices = voices,
                        selectedVoice = selectedVoice,
                        onVoiceSelect = {
                            viewModel.setVoice(it)
                            showVoicesSheet = false
                        },
                        palette = palette
                    )
                }
            }
        }
    }
}

@Composable
fun BottomPlaybackDeck(
    currentPageIndex: Int,
    totalPages: Int,
    playbackState: PlaybackState,
    speechRate: Float,
    palette: ReaderColorPalette,
    theme: ReaderTheme,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onSkipBackward: () -> Unit,
    onPlayPause: () -> Unit,
    onSkipForward: () -> Unit,
    onSpeedChange: (Float) -> Unit
) {
    Card(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        colors = CardDefaults.cardColors(
            containerColor = palette.surfaceColor
        ),
        border = BorderStroke(1.dp, palette.appBarColor),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(16.dp, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Page navigation info
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPrevPage,
                    enabled = currentPageIndex > 0,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Default.KeyboardArrowLeft,
                        contentDescription = "Previous Page",
                        tint = if (currentPageIndex > 0) palette.textColor else palette.unreadTextColor.copy(alpha = 0.3f),
                        modifier = Modifier.size(28.dp)
                    )
                }
                
                Text(
                    text = "Page ${currentPageIndex + 1} of $totalPages",
                    color = palette.textColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
                
                IconButton(
                    onClick = onNextPage,
                    enabled = currentPageIndex + 1 < totalPages,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Default.KeyboardArrowRight,
                        contentDescription = "Next Page",
                        tint = if (currentPageIndex + 1 < totalPages) palette.textColor else palette.unreadTextColor.copy(alpha = 0.3f),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Playback buttons with glowing backgrounds
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Backward
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(palette.appBarColor)
                        .clickable { onSkipBackward() }
                ) {
                    Text("⏪", fontSize = 16.sp)
                }

                Spacer(modifier = Modifier.width(32.dp))

                // Play / Pause glowing button
                val buttonBgColor = palette.textColor
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(buttonBgColor)
                        .shadow(elevation = 6.dp, shape = CircleShape)
                        .clickable { onPlayPause() }
                ) {
                    val playStateLabel = if (playbackState == PlaybackState.PLAYING) "⏸️" else "▶️"
                    Text(
                        text = playStateLabel,
                        fontSize = 26.sp
                    )
                }

                Spacer(modifier = Modifier.width(32.dp))

                // Forward
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(palette.appBarColor)
                        .clickable { onSkipForward() }
                ) {
                    Text("⏩", fontSize = 16.sp)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Speed rate with customized Slider colors
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Speed: ${String.format("%.1f", speechRate)}x",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.unreadTextColor,
                    modifier = Modifier.width(90.dp)
                )
                
                Slider(
                    value = speechRate,
                    onValueChange = onSpeedChange,
                    valueRange = 0.5f..3.0f,
                    steps = 25,
                    colors = SliderDefaults.colors(
                        activeTrackColor = palette.accentColor,
                        thumbColor = palette.accentColor,
                        inactiveTrackColor = palette.unreadTextColor.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun SettingsBottomSheetContent(
    textSize: Float,
    onTextSizeChange: (Float) -> Unit,
    selectedTheme: ReaderTheme,
    onThemeSelect: (ReaderTheme) -> Unit,
    palette: ReaderColorPalette
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Text(
            text = "Reader Configuration",
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = palette.textColor
        )
        
        Spacer(modifier = Modifier.height(20.dp))

        // Text Size section
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Font Size",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textColor
            )
            Text(
                text = "${textSize.toInt()} sp",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = palette.accentColor
            )
        }
        
        Slider(
            value = textSize,
            onValueChange = onTextSizeChange,
            valueRange = 14f..32f,
            steps = 9,
            colors = SliderDefaults.colors(
                activeTrackColor = palette.accentColor,
                thumbColor = palette.accentColor
            )
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Themes section
        Text(
            text = "Reading Theme",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = palette.textColor,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ThemeOptionCard(
                name = "Paper",
                isSelected = selectedTheme == ReaderTheme.LIGHT,
                bg = Color(0xFFF8FAFC),
                border = Color.LightGray,
                text = Color.Black,
                accent = palette.accentColor,
                onClick = { onThemeSelect(ReaderTheme.LIGHT) }
            )
            ThemeOptionCard(
                name = "Cosmos",
                isSelected = selectedTheme == ReaderTheme.DARK,
                bg = Color(0xFF090D16),
                border = Color(0xFF334155),
                text = Color.White,
                accent = palette.accentColor,
                onClick = { onThemeSelect(ReaderTheme.DARK) }
            )
            ThemeOptionCard(
                name = "Sepia",
                isSelected = selectedTheme == ReaderTheme.SEPIA,
                bg = Color(0xFFF7F2EB),
                border = Color(0xFFEADFD4),
                text = Color(0xFF3D302B),
                accent = palette.accentColor,
                onClick = { onThemeSelect(ReaderTheme.SEPIA) }
            )
            ThemeOptionCard(
                name = "Sage",
                isSelected = selectedTheme == ReaderTheme.EYE_CARE,
                bg = Color(0xFFEDF6EE),
                border = Color(0xFFD4E9D8),
                text = Color(0xFF16321F),
                accent = palette.accentColor,
                onClick = { onThemeSelect(ReaderTheme.EYE_CARE) }
            )
        }
        
        Spacer(modifier = Modifier.height(28.dp))
    }
}

@Composable
fun ThemeOptionCard(
    name: String,
    isSelected: Boolean,
    bg: Color,
    border: Color,
    text: Color,
    accent: Color,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = bg),
        border = BorderStroke(
            width = if (isSelected) 3.dp else 1.dp,
            color = if (isSelected) accent else border
        ),
        modifier = Modifier
            .width(76.dp)
            .height(56.dp)
            .clickable { onClick() }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Text(
                text = name,
                color = text,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun VoicesBottomSheetContent(
    voices: List<VoiceOption>,
    selectedVoice: VoiceOption?,
    onVoiceSelect: (VoiceOption) -> Unit,
    palette: ReaderColorPalette
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Text(
            text = "Select Local AI Voice",
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = palette.textColor
        )

        Spacer(modifier = Modifier.height(18.dp))

        if (voices.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Analyzing TTS options...",
                    color = palette.unreadTextColor,
                    fontWeight = FontWeight.Medium
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(voices) { index, voice ->
                    val isSelected = selectedVoice?.id == voice.id
                    
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) palette.sentenceHighlightColor else palette.surfaceColor
                        ),
                        border = BorderStroke(1.dp, if (isSelected) palette.accentColor else palette.appBarColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onVoiceSelect(voice) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = voice.name,
                                    color = palette.textColor,
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = voice.gender,
                                        fontSize = 11.sp,
                                        color = palette.unreadTextColor
                                    )
                                    if (voice.isNeural) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .background(Color(0xFF0284C7).copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "Neural AI",
                                                fontSize = 10.sp,
                                                color = Color(0xFF38BDF8),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                            
                            if (isSelected) {
                                Text("✅", fontSize = 16.sp)
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}
