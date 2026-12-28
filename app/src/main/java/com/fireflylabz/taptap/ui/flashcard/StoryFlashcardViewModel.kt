package com.fireflylabz.taptap.ui.flashcard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fireflylabz.taptap.data.repository.NewsRepositoryImpl
import com.fireflylabz.taptap.domain.model.CategoryRegistry
import com.fireflylabz.taptap.domain.model.NewsCluster
import com.fireflylabz.taptap.domain.model.matchesCategory
import com.fireflylabz.taptap.domain.repository.NewsRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

val CATEGORIES_LIST = CategoryRegistry.categoriesList

sealed interface StoryFlashcardUiState {
    object Loading : StoryFlashcardUiState
    data class Success(
        val currentCategory: String,
        val categoryIndex: Int,
        val currentStoryIndex: Int,
        val currentCluster: NewsCluster?,
        val totalStoriesInCategory: Int,
        val categoryCounts: Map<String, Int> = emptyMap(),
        val categories: List<String> = CATEGORIES_LIST
    ) : StoryFlashcardUiState
    data class Empty(
        val category: String,
        val categoryCounts: Map<String, Int> = emptyMap()
    ) : StoryFlashcardUiState
}

class StoryFlashcardViewModel(
    val initialCategory: String,
    private val repository: NewsRepository = NewsRepositoryImpl()
) : ViewModel() {

    class Factory(private val category: String) : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StoryFlashcardViewModel(category) as T
        }
    }

    private val _categoryIndex = MutableStateFlow(
        CATEGORIES_LIST.indexOfFirst { it.equals(initialCategory, ignoreCase = true) }.coerceAtLeast(0)
    )
    private val _storyIndex = MutableStateFlow(0)
    private var allClusters: List<NewsCluster> = emptyList()

    init {
        viewModelScope.launch {
            repository.getTrendingClusters().collect { list ->
                allClusters = list
                val stories = getStoriesForCurrentCategory()
                if (_storyIndex.value >= stories.size) {
                    _storyIndex.value = 0
                }
            }
        }
    }

    val uiState: StateFlow<StoryFlashcardUiState> = combine(
        _categoryIndex,
        _storyIndex,
        repository.getTrendingClusters()
    ) { catIdx, storyIdx, clusters ->
        allClusters = clusters
        val category = CATEGORIES_LIST.getOrElse(catIdx) { CATEGORIES_LIST[0] }
        val categoryStories = if (category == "Top 10 News") {
            clusters.take(10)
        } else if (category == "All") {
            clusters
        } else {
            clusters.filter { matchesCategory(it.displayCategory, category) }
        }

        val counts = clusters.groupingBy { it.displayCategory.trim() }.eachCount()

        if (categoryStories.isEmpty()) {
            StoryFlashcardUiState.Empty(
                category = category,
                categoryCounts = counts
            )
        } else {
            val safeStoryIdx = storyIdx.coerceIn(0, categoryStories.size - 1)
            StoryFlashcardUiState.Success(
                currentCategory = category,
                categoryIndex = catIdx,
                currentStoryIndex = safeStoryIdx,
                currentCluster = categoryStories[safeStoryIdx],
                totalStoriesInCategory = categoryStories.size,
                categoryCounts = counts
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StoryFlashcardUiState.Loading
    )

    private fun getStoriesForCurrentCategory(): List<NewsCluster> {
        val category = CATEGORIES_LIST.getOrElse(_categoryIndex.value) { CATEGORIES_LIST[0] }
        return if (category == "Top 10 News") {
            allClusters.take(10)
        } else if (category == "All") {
            allClusters
        } else {
            allClusters.filter { matchesCategory(it.displayCategory, category) }
        }
    }

    fun nextStory() {
        val stories = getStoriesForCurrentCategory()
        if (stories.isNotEmpty() && _storyIndex.value < stories.size - 1) {
            _storyIndex.value++
        }
    }

    fun previousStory() {
        if (_storyIndex.value > 0) {
            _storyIndex.value--
        }
    }

    fun nextCategory() {
        if (_categoryIndex.value < CATEGORIES_LIST.size - 1) {
            _categoryIndex.value++
            _storyIndex.value = 0
        }
    }

    fun previousCategory() {
        if (_categoryIndex.value > 0) {
            _categoryIndex.value--
            _storyIndex.value = 0
        }
    }

    fun selectCategory(category: String) {
        val idx = CATEGORIES_LIST.indexOfFirst { it.equals(category, ignoreCase = true) }.coerceAtLeast(0)
        _categoryIndex.value = idx
        _storyIndex.value = 0
    }
}
