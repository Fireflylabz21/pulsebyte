package com.fireflylabz.taptap.ui.toonnews

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fireflylabz.taptap.data.repository.ToonNewsRepository
import com.fireflylabz.taptap.domain.model.ToonNewsItem
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToonNewsScreen(
    viewModel: ToonNewsViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    onBackClick: () -> Unit,
    onReadOriginal: (String) -> Unit
) {
    val items by viewModel.items.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val selectedTone by viewModel.selectedTone.collectAsState()
    val feedMode by viewModel.feedMode.collectAsState()

    val context = LocalContext.current
    var toastMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2000L)
            toastMessage = null
        }
    }

    val filteredItems = remember(items, selectedCategory) {
        if (selectedCategory.equals("All", ignoreCase = true)) {
            items
        } else {
            items.filter { it.category.equals(selectedCategory, ignoreCase = true) }
        }
    }

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF09090B))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                // Top header row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = onBackClick) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                        Surface(
                            color = Color(0xFFE11D48),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "T!",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = "ToonNews",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, fontSize = 24.sp),
                            color = Color.White
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Tone dropdown selector
                        var toneMenuExpanded by remember { mutableStateOf(false) }
                        Box {
                            Button(
                                onClick = { toneMenuExpanded = true },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF27272A)),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(selectedTone.displayName, color = Color.White, fontSize = 13.sp)
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color.White)
                            }
                            DropdownMenu(
                                expanded = toneMenuExpanded,
                                onDismissRequest = { toneMenuExpanded = false }
                            ) {
                                ToonTone.entries.forEach { tone ->
                                    DropdownMenuItem(
                                        text = { Text(tone.displayName) },
                                        onClick = {
                                            viewModel.setTone(tone)
                                            toneMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // Mode toggle
                        IconButton(
                            onClick = {
                                viewModel.setFeedMode(
                                    if (feedMode == ToonFeedMode.STACK) ToonFeedMode.MASONRY else ToonFeedMode.STACK
                                )
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .background(Color(0xFF27272A), CircleShape)
                        ) {
                            Icon(
                                imageVector = if (feedMode == ToonFeedMode.STACK) Icons.Default.ViewAgenda else Icons.Default.Dashboard,
                                contentDescription = "Toggle Mode",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Category Chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(ToonNewsRepository.categories) { cat ->
                        val isSelected = selectedCategory.equals(cat, ignoreCase = true)
                        Surface(
                            color = if (isSelected) Color(0xFFE11D48) else Color(0xFF18181B),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .clickable { viewModel.setCategory(cat) }
                                .border(1.dp, if (isSelected) Color(0xFFE11D48) else Color(0xFF3F3F46), RoundedCornerShape(16.dp))
                        ) {
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        },
        containerColor = Color(0xFF09090B)
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                items(filteredItems.indices.toList(), key = { index -> filteredItems[index].id }) { index ->
                    val item = filteredItems[index]
                    ToonNewsCard(
                        item = item,
                        currentTone = selectedTone,
                        onReact = { reaction -> viewModel.react(item.id, reaction) },
                        onShare = {
                            val shareIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "${item.headline} — Read more on ToonNews")
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Toon"))
                        },
                        onReadOriginal = {
                            val activity = context as? android.app.Activity
                            if (activity != null) {
                                com.fireflylabz.taptap.util.AdMobHelper.showInterstitial(activity) {
                                    onReadOriginal(item.sourceUrl)
                                }
                            } else {
                                onReadOriginal(item.sourceUrl)
                            }
                        },
                        onToast = { msg -> toastMessage = msg }
                    )

                    // Insert AdMob feed banner every 3 items
                    if ((index + 1) % 3 == 0) {
                        Spacer(modifier = Modifier.height(4.dp))
                        com.fireflylabz.taptap.ui.components.AdMobFeedBanner()
                    }
                }
            }

            // Toast overlay
            if (toastMessage != null) {
                Surface(
                    color = Color(0xFF18181B),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 24.dp)
                ) {
                    Text(
                        text = toastMessage!!,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ToonNewsCard(
    item: ToonNewsItem,
    currentTone: ToonTone,
    onReact: (String) -> Unit,
    onShare: () -> Unit,
    onReadOriginal: () -> Unit,
    onToast: (String) -> Unit
) {
    var isFlipped by remember { mutableStateOf(false) }
    var burstText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(burstText) {
        if (burstText != null) {
            delay(1200L)
            burstText = null
        }
    }

    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(400, easing = FastOutSlowInEasing)
    )

    val speechText = when (currentTone) {
        ToonTone.ROAST -> item.speech.roast
        ToonTone.DEADPAN -> item.speech.deadpan
        ToonTone.ELI5 -> item.speech.eli5
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF18181B)),
        border = BorderStroke(2.dp, Color(0xFF27272A)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 12f * density
            }
    ) {
        if (rotation <= 90f) {
            // Front Face
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                // Header row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color(0xFF27272A),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = item.category.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF38BDF8),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = item.source,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFA1A1AA)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Art Panel with Double Tap Comic Burst
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF27272A))
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    burstText = if (item.category in listOf("World", "Health", "Climate")) {
                                        listOf("WHOA!", "WAIT...", "NOTED!").random()
                                    } else {
                                        listOf("POW!", "HAHA!", "BOOM!", "ZAP!").random()
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = item.imageUrl,
                        contentDescription = item.visualGag,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (burstText != null) {
                        Surface(
                            color = Color(0xFFE11D48),
                            shape = CircleShape,
                            shadowElevation = 8.dp
                        ) {
                            Text(
                                text = burstText!!,
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontWeight = FontWeight.Black,
                                    fontSize = 32.sp
                                ),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Speech Bubble
                Surface(
                    color = Color(0xFF27272A),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = speechText,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            fontWeight = FontWeight.Medium
                        ),
                        color = Color(0xFFF4F4F5),
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Headline
                Text(
                    text = item.headline,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        lineHeight = 24.sp
                    ),
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Emoji Reactions Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ReactionButton("😂", item.laughCount) { onReact("laugh") }
                    ReactionButton("🔥", item.fireCount) { onReact("fire") }
                    ReactionButton("🤯", item.mindBlownCount) { onReact("mindBlown") }
                    ReactionButton("👏", item.clapCount) { onReact("clap") }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Action Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { isFlipped = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF38BDF8)),
                        border = BorderStroke(1.dp, Color(0xFF38BDF8))
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Facts ↺")
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = {
                                onToast("Link copied to clipboard!")
                                onShare()
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .background(Color(0xFF27272A), CircleShape)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        } else {
            // Back Face (Facts)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { rotationY = 180f }
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color(0xFF38BDF8),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "FACT CHECK",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.Black,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = item.source,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFA1A1AA)
                    )
                }

                Text(
                    text = item.headline,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(4.dp))

                item.facts.forEach { fact ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(text = "•", color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)
                        Text(
                            text = fact,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFD4D4D8)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { isFlipped = false },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF38BDF8)),
                        border = BorderStroke(1.dp, Color(0xFF38BDF8))
                    ) {
                        Text("Back to Toon ↺")
                    }

                    Button(
                        onClick = onReadOriginal,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8))
                    ) {
                        Text("Source Article", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun ReactionButton(emoji: String, count: Int, onClick: () -> Unit) {
    Surface(
        color = Color(0xFF27272A),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(text = emoji, fontSize = 16.sp)
            Text(text = count.toString(), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}
