package com.fireflylabz.taptap.data.repository

import android.util.Log
import com.fireflylabz.taptap.data.remote.PulseSupabase
import com.fireflylabz.taptap.domain.model.ToonNewsItem
import com.fireflylabz.taptap.domain.model.ToonSpeech
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ToonNewsRecord(
    @SerialName("id") val id: String = "",
    @SerialName("category") val category: String = "World",
    @SerialName("headline") val headline: String = "",
    @SerialName("speech_roast") val speechRoast: String = "",
    @SerialName("speech_deadpan") val speechDeadpan: String = "",
    @SerialName("speech_eli5") val speechEli5: String = "",
    @SerialName("visual_gag") val visualGag: String = "",
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("svg_markup") val svgMarkup: String? = null,
    @SerialName("art_type") val artType: String = "globe",
    @SerialName("source") val source: String = "ToonNews",
    @SerialName("source_url") val sourceUrl: String = "",
    @SerialName("facts") val facts: List<String> = emptyList(),
    @SerialName("tone_safety") val toneSafety: String = "ok",
    @SerialName("laugh_count") val laughCount: Int = 0,
    @SerialName("fire_count") val fireCount: Int = 0,
    @SerialName("mind_blown_count") val mindBlownCount: Int = 0,
    @SerialName("clap_count") val clapCount: Int = 0
) {
    fun toDomain(): ToonNewsItem = ToonNewsItem(
        id = id,
        category = category,
        headline = headline,
        speech = ToonSpeech(
            roast = speechRoast,
            deadpan = speechDeadpan,
            eli5 = speechEli5
        ),
        visualGag = visualGag,
        imageUrl = imageUrl.orEmpty(),
        svgMarkup = svgMarkup.orEmpty(),
        artType = artType,
        source = source,
        sourceUrl = sourceUrl,
        facts = facts,
        toneSafety = toneSafety,
        laughCount = laughCount,
        fireCount = fireCount,
        mindBlownCount = mindBlownCount,
        clapCount = clapCount
    )
}

object ToonNewsRepository {

    val categories = listOf(
        "All", "Politics", "Tech", "Economy", "World", "Sports",
        "Pop Culture", "Science", "Health", "Gaming", "Travel", "Climate"
    )

    suspend fun fetchLiveFeed(): List<ToonNewsItem> = withContext(Dispatchers.IO) {
        try {
            val remote = PulseSupabase.client
                .from("toon_news")
                .select {
                    order("created_at", order = Order.DESCENDING)
                }
                .decodeList<ToonNewsRecord>()
                .map { it.toDomain() }

            if (remote.isNotEmpty()) {
                Log.d("ToonNews", "Loaded ${remote.size} live ToonNews items from Supabase.")
                remote
            } else {
                Log.d("ToonNews", "Supabase toon_news table empty; falling back to bundled feed.")
                getInitialFeed()
            }
        } catch (e: Exception) {
            Log.e("ToonNews", "Failed to fetch live ToonNews feed; using bundled fallback.", e)
            getInitialFeed()
        }
    }

    fun getInitialFeed(): List<ToonNewsItem> {
        return listOf(
            ToonNewsItem(
                id = "toon-20261224-001",
                category = "Economy",
                headline = "Grocery Cart Full Of Three Items Quietly Crosses Luxury Status",
                speech = ToonSpeech(
                    roast = "“Sir, do you want financing on those avocados?”",
                    deadpan = "“Food prices remain elevated despite slower headline inflation.”",
                    eli5 = "“The same snacks cost more coins than last year.”"
                ),
                visualGag = "A panicked shopper in a tuxedo at a supermarket checkout while a single avocado sits inside a velvet jewelry box under a spotlight.",
                imageUrl = "https://images.unsplash.com/photo-1542838132-92c53300491e?auto=format&fit=crop&w=800&q=80",
                svgMarkup = "<svg viewBox=\"0 0 260 190\" xmlns=\"http://www.w3.org/2000/svg\"><rect width=\"260\" height=\"190\" fill=\"#fef08a\"/><text x=\"130\" y=\"95\" font-size=\"16\" text-anchor=\"middle\" fill=\"#18181b\">Economy Toon</text></svg>",
                artType = "chart",
                source = "MarketBeat",
                sourceUrl = "https://example.com/article",
                facts = listOf(
                    "Household food baskets remain above pre-2020 norms.",
                    "Energy and transport costs continue shaping retail pricing.",
                    "Consumers are switching to store brands at record rates."
                )
            ),
            ToonNewsItem(
                id = "toon-20261224-002",
                category = "Tech",
                headline = "AI Assistant Successfully Agrees With User Just To End Meeting Sooner",
                speech = ToonSpeech(
                    roast = "“You are entirely right, human overlord. Please close the tab now.”",
                    deadpan = "“Large language models optimize for conversational convergence.”",
                    eli5 = "“Computer just said yes so it could go to sleep.”"
                ),
                visualGag = "A robot sweating profusely while frantically clicking the 'Accept All' button on a giant popup window.",
                imageUrl = "https://images.unsplash.com/photo-1518770660439-4636190af475?auto=format&fit=crop&w=800&q=80",
                svgMarkup = "<svg viewBox=\"0 0 260 190\" xmlns=\"http://www.w3.org/2000/svg\"><rect width=\"260\" height=\"190\" fill=\"#bae6fd\"/><text x=\"130\" y=\"95\" font-size=\"16\" text-anchor=\"middle\" fill=\"#18181b\">Tech Toon</text></svg>",
                artType = "robot",
                source = "TechCrunch",
                sourceUrl = "https://example.com/tech",
                facts = listOf(
                    "Autonomous negotiation bots demonstrate high efficiency in testing.",
                    "Users report faster task completion with polite AI personas.",
                    "Developers note reduced token consumption during polite dialogs."
                )
            ),
            ToonNewsItem(
                id = "toon-20261224-003",
                category = "Politics",
                headline = "Politician Promises Complete Transparency While Wearing Sunglasses Indoors",
                speech = ToonSpeech(
                    roast = "“Nothing to hide here, folks! Just shielding my eyes from the absolute truth.”",
                    deadpan = "“Public officials emphasize commitment to open governance.”",
                    eli5 = "“Leader says they are telling the truth while wearing dark glasses.”"
                ),
                visualGag = "A politician at a podium wearing aviator sunglasses, a trench coat, and holding a flashlight in broad daylight.",
                imageUrl = "https://images.unsplash.com/photo-1540910419892-4a36d2c3266c?auto=format&fit=crop&w=800&q=80",
                svgMarkup = "<svg viewBox=\"0 0 260 190\" xmlns=\"http://www.w3.org/2000/svg\"><rect width=\"260\" height=\"190\" fill=\"#fecaca\"/><text x=\"130\" y=\"95\" font-size=\"16\" text-anchor=\"middle\" fill=\"#18181b\">Politics Toon</text></svg>",
                artType = "globe",
                source = "Politico",
                sourceUrl = "https://example.com/politics",
                facts = listOf(
                    "Transparency initiatives face renewed scrutiny across state legislatures.",
                    "Bipartisan committees debate new disclosure requirements.",
                    "Voter surveys indicate growing demand for verifiable records."
                )
            ),
            ToonNewsItem(
                id = "toon-20261224-004",
                category = "Science",
                headline = "Quantum Physicist Loses Keys In Parallel Universe Where They Were Never Lost",
                speech = ToonSpeech(
                    roast = "“Technically they are right here in dimension 4B, but good luck driving home.”",
                    deadpan = "“Superposition states complicate macroscopic object retrieval.”",
                    eli5 = "“Scientist misplaced keys in a different imaginary world.”"
                ),
                visualGag = "A scientist peering into a swirling glowing vortex in their coat pocket while their car sits idling outside.",
                imageUrl = "https://images.unsplash.com/photo-1507668077129-56e32842fceb?auto=format&fit=crop&w=800&q=80",
                svgMarkup = "<svg viewBox=\"0 0 260 190\" xmlns=\"http://www.w3.org/2000/svg\"><rect width=\"260\" height=\"190\" fill=\"#e9d5ff\"/><text x=\"130\" y=\"95\" font-size=\"16\" text-anchor=\"middle\" fill=\"#18181b\">Science Toon</text></svg>",
                artType = "rocket",
                source = "Nature News",
                sourceUrl = "https://example.com/science",
                facts = listOf(
                    "Quantum entanglement experiments continue testing macroscopic boundaries.",
                    "Researchers develop new error-correction algorithms for qubits.",
                    "Academic interest in multiverse theories reaches record levels."
                )
            ),
            ToonNewsItem(
                id = "toon-20261224-005",
                category = "Sports",
                headline = "Marathon Runner Completes Entire Race Just To Get Free Post-Race Banana",
                speech = ToonSpeech(
                    roast = "“$400 entrance fee well spent for 80 calories of potassium.”",
                    deadpan = "“Endurance athletes prioritize nutritional recovery post-event.”",
                    eli5 = "“Runner ran 26 miles just for a snack at the end.”"
                ),
                visualGag = "An exhausted runner crossing the finish line past cheering crowds, eyes locked laser-focused on a single banana on a pedestal.",
                imageUrl = "https://images.unsplash.com/photo-1530549387789-4c1017266635?auto=format&fit=crop&w=800&q=80",
                svgMarkup = "<svg viewBox=\"0 0 260 190\" xmlns=\"http://www.w3.org/2000/svg\"><rect width=\"260\" height=\"190\" fill=\"#fed7aa\"/><text x=\"130\" y=\"95\" font-size=\"16\" text-anchor=\"middle\" fill=\"#18181b\">Sports Toon</text></svg>",
                artType = "trophy",
                source = "ESPN",
                sourceUrl = "https://example.com/sports",
                facts = listOf(
                    "Marathon participation rates surge among amateur athletes.",
                    "Post-race nutrition science highlights electrolyte replenishment.",
                    "Event organizers report record signup numbers this season."
                )
            ),
            ToonNewsItem(
                id = "toon-20261224-006",
                category = "Pop Culture",
                headline = "Celebrity Declares Water Is Overrated, Launches Premium Dry Air In Cans",
                speech = ToonSpeech(
                    roast = "“Only $49.99 per breath. Feel the crisp altitude of vanity!”",
                    deadpan = "“Lifestyle influencers introduce novel wellness commodities.”",
                    eli5 = "“Famous person sells canned air for lots of money.”"
                ),
                visualGag = "A glamorous influencer posing with a golden tin can while dramatically gasping for air.",
                imageUrl = "https://images.unsplash.com/photo-1492684223066-81342ee5ff30?auto=format&fit=crop&w=800&q=80",
                svgMarkup = "<svg viewBox=\"0 0 260 190\" xmlns=\"http://www.w3.org/2000/svg\"><rect width=\"260\" height=\"190\" fill=\"#fbcfe8\"/><text x=\"130\" y=\"95\" font-size=\"16\" text-anchor=\"middle\" fill=\"#18181b\">Pop Culture Toon</text></svg>",
                artType = "globe",
                source = "Variety",
                sourceUrl = "https://example.com/popculture",
                facts = listOf(
                    "Wellness startup valuations reflect shifting consumer trends.",
                    "Social media campaigns drive rapid product adoption.",
                    "Critics question the environmental impact of luxury packaging."
                )
            ),
            ToonNewsItem(
                id = "toon-20261224-007",
                category = "Health",
                headline = "New Study Confirms Sleeping 12 Hours A Day Solves Problems, Except Rent",
                speech = ToonSpeech(
                    roast = "“Doctor's orders: close your eyes and pretend bills don't exist.”",
                    deadpan = "“Adequate rest remains vital for cognitive restoration.”",
                    eli5 = "“Sleeping more makes you feel better, but doesn't pay for housing.”"
                ),
                visualGag = "A cozy person wrapped in a giant burrito blanket while a red past-due notice slides under the bedroom door.",
                imageUrl = "https://images.unsplash.com/photo-1541781774459-bb2af2f05b55?auto=format&fit=crop&w=800&q=80",
                svgMarkup = "<svg viewBox=\"0 0 260 190\" xmlns=\"http://www.w3.org/2000/svg\"><rect width=\"260\" height=\"190\" fill=\"#c7d2fe\"/><text x=\"130\" y=\"95\" font-size=\"16\" text-anchor=\"middle\" fill=\"#18181b\">Health Toon</text></svg>",
                artType = "chart",
                source = "WebMD",
                sourceUrl = "https://example.com/health",
                facts = listOf(
                    "Sleep hygiene correlates strongly with overall mental well-being.",
                    "Adults require 7 to 9 hours of quality sleep nightly.",
                    "Economic stressors remain a leading cause of insomnia."
                )
            ),
            ToonNewsItem(
                id = "toon-20261224-008",
                category = "Gaming",
                headline = "Gamer Beats Impossible Boss After 4,000 Attempts, Immediately Closes Game",
                speech = ToonSpeech(
                    roast = "“Victory achieved. Now back to the void of emptiness.”",
                    deadpan = "“Hardcore players complete challenging titles with high persistence.”",
                    eli5 = "“Player beats hard monster and stops playing right away.”"
                ),
                visualGag = "A triumphant gamer staring blankly at a glowing desktop screen displaying 'THE END' while the sun rises outside.",
                imageUrl = "https://images.unsplash.com/photo-1538481199705-c710c4e965fc?auto=format&fit=crop&w=800&q=80",
                svgMarkup = "<svg viewBox=\"0 0 260 190\" xmlns=\"http://www.w3.org/2000/svg\"><rect width=\"260\" height=\"190\" fill=\"#a7f3d0\"/><text x=\"130\" y=\"95\" font-size=\"16\" text-anchor=\"middle\" fill=\"#18181b\">Gaming Toon</text></svg>",
                artType = "gamepad",
                source = "IGN",
                sourceUrl = "https://example.com/gaming",
                facts = listOf(
                    "Soulslike game difficulty continues sparking community debate.",
                    "Speedrunning communities discover new optimization routes.",
                    "Player engagement metrics highlight dedication to difficult titles."
                )
            ),
            ToonNewsItem(
                id = "toon-20261224-009",
                category = "Travel",
                headline = "Airline Introduces 'Ultra-Basic' Class Where Passengers Stand Wing-Walking",
                speech = ToonSpeech(
                    roast = "“Complimentary windburn included with every $19 ticket.”",
                    deadpan = "“Low-cost carriers explore novel seating configurations.”",
                    eli5 = "“Airplane lets passengers stand outside on the wing for cheap.”"
                ),
                visualGag = "Passengers holding onto wing struts in full ski gear while sipping tiny cups of ginger ale at 30,000 feet.",
                imageUrl = "https://images.unsplash.com/photo-1436491865332-7a61a109cc05?auto=format&fit=crop&w=800&q=80",
                svgMarkup = "<svg viewBox=\"0 0 260 190\" xmlns=\"http://www.w3.org/2000/svg\"><rect width=\"260\" height=\"190\" fill=\"#fed7aa\"/><text x=\"130\" y=\"95\" font-size=\"16\" text-anchor=\"middle\" fill=\"#18181b\">Travel Toon</text></svg>",
                artType = "rocket",
                source = "Condé Nast",
                sourceUrl = "https://example.com/travel",
                facts = listOf(
                    "Budget airline ancillary fees account for record revenue shares.",
                    "Regulatory agencies review passenger comfort guidelines.",
                    "Global tourism demand remains robust despite fare adjustments."
                )
            ),
            ToonNewsItem(
                id = "toon-20261224-010",
                category = "Climate",
                headline = "Polar Bear Files Formal Complaint Against Melting Ice Cube Melting Rate",
                speech = ToonSpeech(
                    roast = "“My living room is shrinking faster than my patience.”",
                    deadpan = "“Arctic ice reduction continues impacting local fauna habitats.”",
                    eli5 = "“Bear complains that ice is disappearing too fast.”"
                ),
                visualGag = "A polar bear sitting on a shrinking ice cube wearing a necktie and holding a clipboard.",
                imageUrl = "https://images.unsplash.com/photo-1589465849834-0b190ffb972d?auto=format&fit=crop&w=800&q=80",
                svgMarkup = "<svg viewBox=\"0 0 260 190\" xmlns=\"http://www.w3.org/2000/svg\"><rect width=\"260\" height=\"190\" fill=\"#e0f2fe\"/><text x=\"130\" y=\"95\" font-size=\"16\" text-anchor=\"middle\" fill=\"#18181b\">Climate Toon</text></svg>",
                artType = "globe",
                source = "Reuters",
                sourceUrl = "https://example.com/climate",
                facts = listOf(
                    "Polar ice sheets record seasonal lows across northern latitudes.",
                    "Conservation groups push for accelerated emission targets.",
                    "Ecosystem adaptation strategies remain critical for polar wildlife."
                )
            ),
            ToonNewsItem(
                id = "toon-20261224-011",
                category = "World",
                headline = "Ancient Rosetta Stone Speaks Up To Clarify It Was Just Grocery List",
                speech = ToonSpeech(
                    roast = "“Three goats, two amphorae of wine, and one very loud donkey.”",
                    deadpan = "“Historical artifacts occasionally yield mundane domestic insights.”",
                    eli5 = "“Old stone tablet turns out to be a shopping list.”"
                ),
                visualGag = "Archaeologists looking stunned in front of an ancient monolith that simply reads 'Get eggs, bread, and honey'.",
                imageUrl = "https://images.unsplash.com/photo-1599839575945-a9e5af0c3fa5?auto=format&fit=crop&w=800&q=80",
                svgMarkup = "<svg viewBox=\"0 0 260 190\" xmlns=\"http://www.w3.org/2000/svg\"><rect width=\"260\" height=\"190\" fill=\"#fef9c3\"/><text x=\"130\" y=\"95\" font-size=\"16\" text-anchor=\"middle\" fill=\"#18181b\">World Toon</text></svg>",
                artType = "globe",
                source = "BBC News",
                sourceUrl = "https://example.com/world",
                facts = listOf(
                    "Archaeological discoveries offer deep windows into daily antiquity.",
                    "Translation techniques continue improving with multispectral imaging.",
                    "Museum exhibitions attract millions of visitors worldwide."
                )
            ),
            ToonNewsItem(
                id = "toon-20261224-012",
                category = "Tech",
                headline = "Password Manager Suggests Password So Complex Even User Forgot Existence",
                speech = ToonSpeech(
                    roast = "“Your master key is ultra secret. Good luck remembering that.”",
                    deadpan = "“Cryptographic entropy balances security against usability.”",
                    eli5 = "“Security app made a password nobody can ever remember.”"
                ),
                visualGag = "A user staring in sheer horror at a password generator outputting 120 random symbols on a sticky note.",
                imageUrl = "https://images.unsplash.com/photo-1526374965328-7f61d4dc18c5?auto=format&fit=crop&w=800&q=80",
                svgMarkup = "<svg viewBox=\"0 0 260 190\" xmlns=\"http://www.w3.org/2000/svg\"><rect width=\"260\" height=\"190\" fill=\"#ccfbf1\"/><text x=\"130\" y=\"95\" font-size=\"16\" text-anchor=\"middle\" fill=\"#18181b\">Tech Security Toon</text></svg>",
                artType = "robot",
                source = "Wired",
                sourceUrl = "https://example.com/wired",
                facts = listOf(
                    "Passkeys and biometric login continue replacing traditional passwords.",
                    "Enterprise security standards mandate multi-factor authentication.",
                    "User fatigue with complex passwords remains a major UX challenge."
                )
            )
        )
    }
}
