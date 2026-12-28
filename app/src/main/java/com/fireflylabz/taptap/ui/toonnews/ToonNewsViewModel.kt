package com.fireflylabz.taptap.ui.toonnews

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fireflylabz.taptap.data.repository.ToonNewsRepository
import com.fireflylabz.taptap.domain.model.ToonNewsItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class ToonTone(val displayName: String) {
    ROAST("Roast"),
    DEADPAN("Deadpan"),
    ELI5("ELI5")
}

enum class ToonFeedMode {
    STACK,
    MASONRY
}

class ToonNewsViewModel : ViewModel() {

    private val _items = MutableStateFlow<List<ToonNewsItem>>(emptyList())
    val items: StateFlow<List<ToonNewsItem>> = _items.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _selectedTone = MutableStateFlow(ToonTone.ROAST)
    val selectedTone: StateFlow<ToonTone> = _selectedTone.asStateFlow()

    private val _feedMode = MutableStateFlow(ToonFeedMode.STACK)
    val feedMode: StateFlow<ToonFeedMode> = _feedMode.asStateFlow()

    init {
        loadFeed()
    }

    fun loadFeed() {
        viewModelScope.launch {
            if (_items.value.isEmpty()) {
                _items.value = ToonNewsRepository.getInitialFeed()
            }
            _items.value = ToonNewsRepository.fetchLiveFeed()
        }
    }

    fun setCategory(category: String) {
        _selectedCategory.value = category
    }

    fun setTone(tone: ToonTone) {
        _selectedTone.value = tone
    }

    fun setFeedMode(mode: ToonFeedMode) {
        _feedMode.value = mode
    }

    fun react(itemId: String, reactionType: String) {
        _items.value = _items.value.map { item ->
            if (item.id == itemId) {
                when (reactionType) {
                    "laugh" -> item.copy(laughCount = item.laughCount + 1)
                    "fire" -> item.copy(fireCount = item.fireCount + 1)
                    "mindBlown" -> item.copy(mindBlownCount = item.mindBlownCount + 1)
                    "clap" -> item.copy(clapCount = item.clapCount + 1)
                    else -> item
                }
            } else {
                item
            }
        }
    }
}
