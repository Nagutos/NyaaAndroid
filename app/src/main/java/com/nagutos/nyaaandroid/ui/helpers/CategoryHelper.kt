package com.nagutos.nyaaandroid.ui.helpers

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.nagutos.nyaaandroid.R
import com.nagutos.nyaaandroid.model.NyaaSite

/**
 * A category as Nyaa codes it (the "c" query param, e.g. "1_2"). [nyaaName] is the start of
 * the English name the site shows, in its list and on its detail page: favorites saved by older
 * versions of the app store that name instead of the code. A [badge] replaces the [icon].
 */
class SubCategory(
    val code: String,
    @StringRes val labelRes: Int,
    val nyaaName: String,
    val color: Color,
    val icon: ImageVector,
    val badge: String? = null
)

class MainCategory(@StringRes val labelRes: Int, val id: String, val subs: List<SubCategory>)

private val ANIME = Color(0xFFEF5350)
private val AUDIO = Color(0xFF7E57C2)
private val ORANGE = Color(0xFFFFA726)
private val LIVE_ACTION = Color(0xFFFF7043)
private val PINK = Color(0xFFEC407A)
private val CYAN = Color(0xFF26C6DA)
private val DOUJINSHI = Color(0xFFAB47BC)
val UNKNOWN_CATEGORY_COLOR = Color(0xFF78909C)
val UNKNOWN_CATEGORY_ICON = Icons.Rounded.FolderOpen

private val ALL = MainCategory(R.string.category_all, "0", emptyList())

private val NYAA_CATEGORIES = listOf(
    ALL,
    MainCategory(R.string.category_anime, "1", listOf(
        SubCategory("1_1", R.string.subcategory_amv, "Anime - AMV", ANIME, Icons.Rounded.Movie, "AMV"),
        SubCategory("1_2", R.string.subcategory_english, "Anime - English", ANIME, Icons.Rounded.ChatBubble),
        SubCategory("1_3", R.string.subcategory_non_english, "Anime - Non-English", ANIME, Icons.Rounded.Subtitles),
        SubCategory("1_4", R.string.subcategory_raw, "Anime - Raw", ANIME, Icons.Rounded.LiveTv, "RAW"),
    )),
    MainCategory(R.string.category_audio, "2", listOf(
        SubCategory("2_1", R.string.subcategory_lossless, "Audio - Lossless", AUDIO, Icons.Rounded.Headphones),
        SubCategory("2_2", R.string.subcategory_lossy, "Audio - Lossy", AUDIO, Icons.Rounded.MusicNote),
    )),
    MainCategory(R.string.category_literature, "3", listOf(
        SubCategory("3_1", R.string.subcategory_english, "Literature - English", ORANGE, Icons.AutoMirrored.Rounded.MenuBook),
        SubCategory("3_2", R.string.subcategory_non_english, "Literature - Non-English", ORANGE, Icons.AutoMirrored.Rounded.MenuBook),
        SubCategory("3_3", R.string.subcategory_raw, "Literature - Raw", ORANGE, Icons.AutoMirrored.Rounded.MenuBook, "文学"),
    )),
    MainCategory(R.string.category_live_action, "4", listOf(
        SubCategory("4_1", R.string.subcategory_english, "Live Action - English", LIVE_ACTION, Icons.Rounded.Theaters),
        // The list says "Idol/PV", the detail page "Idol/Promotional Video".
        SubCategory("4_2", R.string.subcategory_idol_pv, "Live Action - Idol", LIVE_ACTION, Icons.Rounded.Theaters, "Idol"),
        SubCategory("4_3", R.string.subcategory_non_english, "Live Action - Non-English", LIVE_ACTION, Icons.Rounded.Theaters),
        SubCategory("4_4", R.string.subcategory_raw, "Live Action - Raw", LIVE_ACTION, Icons.Rounded.Theaters, "RAW"),
    )),
    MainCategory(R.string.category_pictures, "5", listOf(
        SubCategory("5_1", R.string.subcategory_graphics, "Pictures - Graphics", PINK, Icons.Rounded.PhotoLibrary),
        SubCategory("5_2", R.string.subcategory_photos, "Pictures - Photos", PINK, Icons.Rounded.PhotoLibrary),
    )),
    MainCategory(R.string.category_software, "6", listOf(
        // "Apps" in the list, "Applications" on the detail page.
        SubCategory("6_1", R.string.subcategory_apps, "Software - App", CYAN, Icons.Rounded.Apps),
        SubCategory("6_2", R.string.subcategory_games, "Software - Games", CYAN, Icons.Rounded.SportsEsports),
    )),
)

// Sukebei (18+) has a different tree, and reuses the same codes for other categories.
private val SUKEBEI_CATEGORIES = listOf(
    ALL,
    MainCategory(R.string.category_art, "1", listOf(
        SubCategory("1_1", R.string.subcategory_anime, "Art - Anime", ANIME, Icons.Rounded.LiveTv),
        SubCategory("1_2", R.string.subcategory_doujinshi, "Art - Doujinshi", DOUJINSHI, Icons.AutoMirrored.Rounded.MenuBook),
        SubCategory("1_3", R.string.subcategory_games, "Art - Games", CYAN, Icons.Rounded.SportsEsports),
        SubCategory("1_4", R.string.subcategory_manga, "Art - Manga", ORANGE, Icons.AutoMirrored.Rounded.MenuBook),
        SubCategory("1_5", R.string.subcategory_pictures, "Art - Pictures", PINK, Icons.Rounded.PhotoLibrary),
    )),
    MainCategory(R.string.category_real_life, "2", listOf(
        // "Photobooks" in the list, "Photobook and Pictures" on the detail page.
        SubCategory("2_1", R.string.subcategory_photobooks, "Real Life - Photobook", PINK, Icons.Rounded.PhotoLibrary),
        SubCategory("2_2", R.string.subcategory_videos, "Real Life - Videos", PINK, Icons.Rounded.Movie),
    )),
)

fun categoriesOf(site: NyaaSite): List<MainCategory> =
    if (site == NyaaSite.SUKEBEI) SUKEBEI_CATEGORIES else NYAA_CATEGORIES

/** The category [category] names on [site]: a code ("1_2") or, from older favorites, Nyaa's English name. */
fun findCategory(category: String, site: NyaaSite): Pair<MainCategory, SubCategory>? {
    for (main in categoriesOf(site)) for (sub in main.subs) {
        if (sub.code == category || category.startsWith(sub.nyaaName)) return main to sub
    }
    return null
}
