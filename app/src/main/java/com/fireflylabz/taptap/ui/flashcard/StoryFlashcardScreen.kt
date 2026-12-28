package com.fireflylabz.taptap.ui.flashcard

import android.content.Context
import android.speech.tts.TextToSpeech
import android.view.HapticFeedbackConstants
import androidx.core.content.edit
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import coil.compose.AsyncImage
import com.fireflylabz.taptap.R
import com.fireflylabz.taptap.domain.model.CategoryRegistry
import com.fireflylabz.taptap.ui.components.AdMobFeedBanner
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryFlashcardScreen(
    viewModel: StoryFlashcardViewModel,
    onBackClick: () -> Unit,
    onReadOriginalClick: (String) -> Unit,
    onAboutClick: () -> Unit,
    pinnedCategories: Set<String> = emptySet(),
    onTogglePinCategory: (String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val view = LocalView.current
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var isPlayingAudio by remember { mutableStateOf(false) }

    val prefs = remember { context.getSharedPreferences("pulse_prefs", Context.MODE_PRIVATE) }
    var showGestureHint by remember {
        mutableStateOf(!prefs.getBoolean("key_seen_gesture_hint", false))
    }

    val dismissHint = {
        prefs.edit { putBoolean("key_seen_gesture_hint", true) }
        showGestureHint = false
    }

    DisposableEffect(Unit) {
        val ttsInstance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
            }
        }
        tts = ttsInstance
        onDispose {
            ttsInstance.stop()
            ttsInstance.shutdown()
        }
    }

    val currentCat = when (val state = uiState) {
        is StoryFlashcardUiState.Success -> state.currentCategory
        is StoryFlashcardUiState.Empty -> state.category
        else -> "News"
    }
    val categoryCounts = when (val state = uiState) {
        is StoryFlashcardUiState.Success -> state.categoryCounts
        is StoryFlashcardUiState.Empty -> state.categoryCounts
        else -> emptyMap()
    }
    val sortedGridCategories = remember(categoryCounts, pinnedCategories) {
        val raw = CategoryRegistry.categoriesList.filter { it != "All" }
        val pinned = raw.filter { pinnedCategories.contains(it) }
        val unpinned = raw.filter { !pinnedCategories.contains(it) }.sortedByDescending { cat ->
            categoryCounts.entries.firstOrNull { it.key.equals(cat, ignoreCase = true) }?.value ?: 0
        }
        pinned + unpinned
    }
    var showCategorySheet by remember { mutableStateOf(false) }

    val scheme = remember(currentCat) { CategoryRegistry.getFlashcardColorScheme(currentCat) }
    val cluster = (uiState as? StoryFlashcardUiState.Success)?.currentCluster
    val clusterId = cluster?.id ?: ""

    var isBookmarked by remember(clusterId) {
        mutableStateOf(prefs.getBoolean("bookmark_$clusterId", false))
    }

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF09090B))
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                // Header Row (Back arrow, TapTap title, and Audio button)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        AsyncImage(
                            model = R.drawable.app_logo,
                            contentDescription = "PulseZinga Logo",
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "PulseZinga",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            ),
                            color = Color.White
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Audio Briefing Button
                        IconButton(
                            onClick = {
                                if (cluster != null) {
                                    if (isPlayingAudio) {
                                        tts?.stop()
                                        isPlayingAudio = false
                                    } else {
                                        val text = "PulseZinga Daily Audio Briefing. Story: ${cluster.displayTitle}. Key points: ${cluster.displayBullets.joinToString(". ")}"
                                        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
                                        isPlayingAudio = true
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .background(Color(0xFF18181B), CircleShape)
                        ) {
                            Icon(
                                imageVector = if (isPlayingAudio) Icons.Default.Pause else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Audio Briefing",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Settings / Explore by Category Button
                        IconButton(
                            onClick = { showCategorySheet = true },
                            modifier = Modifier
                                .size(40.dp)
                                .background(Color(0xFF18181B), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Explore by Category",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Info / About Us Button
                        IconButton(
                            onClick = onAboutClick,
                            modifier = Modifier
                                .size(40.dp)
                                .background(Color(0xFF18181B), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "About Us",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF09090B))
            ) {
                AdMobFeedBanner()
            }
        },
        containerColor = Color(0xFF09090B)
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = paddingValues.calculateTopPadding(),
                    start = paddingValues.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
                    end = paddingValues.calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
                    bottom = paddingValues.calculateBottomPadding()
                )
                .pointerInput(Unit) {
                    var totalDragX = 0f
                    var totalDragY = 0f
                    detectDragGestures(
                        onDragStart = {
                            totalDragX = 0f
                            totalDragY = 0f
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            totalDragX += dragAmount.x
                            totalDragY += dragAmount.y
                        },
                        onDragEnd = {
                            val swipeThreshold = 60f
                            if (abs(totalDragX) > abs(totalDragY)) {
                                if (totalDragX < -swipeThreshold) {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    viewModel.nextCategory()
                                } else if (totalDragX > swipeThreshold) {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    viewModel.previousCategory()
                                }
                            } else {
                                if (totalDragY < -swipeThreshold) {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    viewModel.nextStory()
                                } else if (totalDragY > swipeThreshold) {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    viewModel.previousStory()
                                }
                            }
                        }
                    )
                }
        ) {
            when (val state = uiState) {
                is StoryFlashcardUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color(0xFF38BDF8))
                    }
                }
                is StoryFlashcardUiState.Empty -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "No stories available for '${state.category}'",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFA1A1AA)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Swipe Left or Right to switch categories",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF38BDF8)
                            )
                        }
                    }
                }
                is StoryFlashcardUiState.Success -> {
                    val activeCluster = state.currentCluster
                    if (activeCluster != null) {
                        // Structured card container matching Home screen layout width & height proportions
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Card(
                                shape = RoundedCornerShape(24.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Brush.linearGradient(scheme.gradientColors))
                                        .padding(20.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        // Upper content (Badge, Title, Bullets)
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            // Category Badge INSIDE the flashcard tile
                                            Surface(
                                                color = scheme.categoryContainer,
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Text(
                                                    text = activeCluster.displayCategory.uppercase(),
                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp,
                                                        letterSpacing = 0.8.sp
                                                    ),
                                                    color = scheme.categoryText,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                )
                                            }

                                            // Title
                                            Text(
                                                text = activeCluster.displayTitle,
                                                style = MaterialTheme.typography.headlineSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 20.sp,
                                                    lineHeight = 28.sp
                                                ),
                                                color = scheme.titleText
                                            )

                                            // Redesigned Calendar Date Stamp Pill below title
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.25f),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.CalendarToday,
                                                        contentDescription = "Publication Date",
                                                        tint = scheme.bulletDot,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Text(
                                                        text = activeCluster.formattedDate,
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            letterSpacing = 0.5.sp
                                                        ),
                                                        color = scheme.bulletText
                                                    )
                                                }
                                            }

                                            // Bullet points
                                            activeCluster.displayBullets.forEach { bullet ->
                                                Row(
                                                    modifier = Modifier.padding(vertical = 3.dp),
                                                    verticalAlignment = Alignment.Top
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .padding(top = 7.dp)
                                                            .size(6.dp)
                                                            .clip(RoundedCornerShape(3.dp))
                                                            .background(scheme.bulletDot)
                                                    )
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                    Text(
                                                        text = bullet,
                                                        style = MaterialTheme.typography.bodyLarge.copy(
                                                            fontSize = 14.sp,
                                                            lineHeight = 21.sp
                                                        ),
                                                        color = scheme.bulletText
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(10.dp))

                                        // Single-Line Bottom Row: Bookmark Icon + Read More Button
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Bookmark / Save Button
                                            IconButton(
                                                onClick = {
                                                    isBookmarked = !isBookmarked
                                                    prefs.edit { putBoolean("bookmark_$clusterId", isBookmarked) }
                                                },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .background(Color.Black.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                                            ) {
                                                Icon(
                                                    imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                                    contentDescription = "Bookmark Story",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }

                                            // Read More Button
                                            Button(
                                                onClick = {
                                                    val targetUrl = activeCluster.sourceUrl?.takeIf { it.isNotBlank() } ?: "https://news.google.com"
                                                    val encoded = java.net.URLEncoder.encode(targetUrl, java.nio.charset.StandardCharsets.UTF_8.toString())
                                                    onReadOriginalClick(encoded)
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                            ) {
                                                Text(
                                                    text = "Read More →",
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 15.sp
                                                    ),
                                                    color = scheme.gradientColors.first()
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Gesture Hint Overlay on First Load Only
            if (showGestureHint) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.7f))
                        .clickable { dismissHint() },
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "💡 Quick Gestures",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF38BDF8)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "• Swipe Up / Down: Next & Previous Story\n• Swipe Left / Right: Switch Categories",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFFAFAFA)
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(
                                onClick = { dismissHint() },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
                            ) {
                                Text("Got it", color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCategorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showCategorySheet = false },
            containerColor = Color(0xFF09090B),
            dragHandle = { BottomSheetDefaults.DragHandle(color = Color(0xFF3F3F46)) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.75f)
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Explore by Category",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ),
                        color = Color.White
                    )
                    Text(
                        text = "See All",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF38BDF8),
                        modifier = Modifier.clickable {
                            viewModel.selectCategory("All")
                            showCategorySheet = false
                        }
                    )
                }

                Text(
                    text = "Showing: $currentCat",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFA1A1AA),
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                val chunkedCategories = sortedGridCategories.chunked(2)
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(chunkedCategories) { rowCategories ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowCategories.forEach { category ->
                                val style = CategoryRegistry.getStyle(category)
                                val isPinned = pinnedCategories.contains(category)
                                val isSelected = currentCat.equals(category, ignoreCase = true)

                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    elevation = CardDefaults.cardElevation(defaultElevation = if (isPinned || isSelected) 4.dp else 2.dp),
                                    border = if (isSelected) BorderStroke(1.5.dp, Color(0xFF38BDF8)) else null,
                                    colors = CardDefaults.cardColors(
                                        containerColor = when {
                                            isSelected -> Color(0xFF0C4A6E)
                                            isPinned -> Color(0xFF1E1B4B)
                                            else -> Color(0xFF18181B)
                                        }
                                    ),
                                    modifier = Modifier
                                        .height(84.dp)
                                        .weight(1f)
                                        .clickable {
                                            viewModel.selectCategory(category)
                                            showCategorySheet = false
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            if (isPinned) {
                                                Text(
                                                    text = "PINNED",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 9.sp
                                                    ),
                                                    color = Color(0xFF38BDF8)
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                            }
                                            Text(
                                                text = style.title,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    lineHeight = 18.sp
                                                ),
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(4.dp))
                                        IconButton(
                                            onClick = { onTogglePinCategory(category) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                                contentDescription = "Pin Category",
                                                tint = if (isPinned) Color(0xFF38BDF8) else Color(0xFFA1A1AA),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            if (rowCategories.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}
