package com.fireflylabz.taptap.domain.model

data class ToonSpeech(
    val roast: String,
    val deadpan: String,
    val eli5: String
)

data class ToonNewsItem(
    val id: String,
    val category: String,
    val headline: String,
    val speech: ToonSpeech,
    val visualGag: String,
    val imageUrl: String,
    val svgMarkup: String,
    val artType: String,
    val source: String,
    val sourceUrl: String,
    val facts: List<String>,
    val toneSafety: String = "ok",
    var laughCount: Int = 42,
    var fireCount: Int = 18,
    var mindBlownCount: Int = 9,
    var clapCount: Int = 27
)
