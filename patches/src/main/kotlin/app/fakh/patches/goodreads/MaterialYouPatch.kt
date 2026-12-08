/*
 * Copyright 2026 amfakh
 * SPDX-License-Identifier: GPL-3.0-only
 */

package app.fakh.patches.goodreads

import app.fakh.patches.goodreads.shared.Constants.COMPATIBILITY_GOODREADS
import app.fakhradio.patches.shared.writeColors
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourcePatch
import org.w3c.dom.Element

/** A Material 3 color: the role of Android 14+ and the tonal palette step Android 12 and 13 use instead. */
private data class Role(val v34: String, val v31: String)

/** An accent step, which is the same resource on every Android version. */
private fun accent(step: Int) = Role("system_accent1_$step", "system_accent1_$step")

private val surfaceLight = Role("system_surface_light", "system_neutral2_50")
private val canvasLight = Role("system_surface_container_low_light", "system_neutral2_100")
private val highLight = Role("system_surface_container_high_light", "system_neutral2_100")
private val borderLight = Role("system_surface_container_highest_light", "system_neutral2_200")
private val textLight = Role("system_on_surface_light", "system_neutral1_900")
private val subtextLight = Role("system_on_surface_variant_light", "system_neutral2_700")
private val outlineLight = Role("system_outline_light", "system_neutral2_500")

private val surfaceDark = Role("system_surface_dark", "system_neutral1_900")
private val cardDark = Role("system_surface_container_dark", "system_neutral1_900")
private val highDark = Role("system_surface_container_high_dark", "system_neutral2_800")
private val borderDark = Role("system_surface_container_highest_dark", "system_neutral2_700")
private val textDark = Role("system_on_surface_dark", "system_neutral1_100")
private val subtextDark = Role("system_on_surface_variant_dark", "system_neutral2_200")
private val outlineDark = Role("system_outline_dark", "system_neutral2_400")

/** Colors that keep their value: library palettes, other brands, states with a meaning, and book cover art. */
private val kept = Regex(
    "^(abc_|m3_|material_|mtrl_|design_|common_|notification_|call_|androidx|cardview_)" +
        "|(?i)brand|amazon|facebook|apple|alert|success|failure|warning|error|destructive|rating|bookcover|book_cover|rc_party|rc_banner|gca_",
)

/** Names of text and icon colors, which sit on top of a surface or a button. */
private val foreground = Regex("(?i)text|icon_fill|inverse_icon")

/** Names of the filled controls that Goodreads paints near-black (light) or cream (dark). */
private val control = Regex("(?i)button_?primary|primary_?button|primary_base|selected|checked|checkbox|radio|toggle|spoiler_switch|progress|fab_|gca_vote_cta_background")

/** The light-theme role of a brand color, or null to keep it. */
private fun lightRole(name: String, rgb: String): Role? = when (rgb) {
    "ffffff", "fefdfc", "fcfbf9" -> surfaceLight.takeUnless { foreground.containsMatchIn(name) }
    "faf8f6", "f4f1ea", "f9f8f4", "fafafa", "f2f2f2", "f5f5f5" -> canvasLight
    "ebebeb", "ebe2d7", "f2eae6", "e9e9e9", "f3f0ea", "ebded1" -> highLight
    "cfccc9", "d6d0c4", "d8d8d8", "e5e5e5", "c2c7cc", "b9ab98" -> borderLight
    "1e1915", "333333", "382110", "604d40", "32362d" ->
        if (!foreground.containsMatchIn(name) && control.containsMatchIn(name)) accent(600) else textLight
    "4f4f4d" -> subtextLight
    "707070", "767676" -> subtextLight
    "8e8e97", "ababb0", "999999" -> outlineLight
    "409970", "3f8363", "377458", "409d69", "00635d", "c69259", "009688" -> accent(600)
    "2b7548", "825445", "a3743d" -> accent(700)
    "003b39" -> accent(800)
    "7fb1ae", "99c1bf" -> accent(300)
    "c0d9d6", "dfecea", "ebf0e5", "b7d6d6" -> accent(100)
    else -> null
}

/** The dark-theme role of a brand color, or null to keep it. */
private fun darkRole(name: String, rgb: String): Role? = when (rgb) {
    "1e1915" -> if (foreground.containsMatchIn(name)) accent(800) else surfaceDark
    "32362d" -> cardDark
    "4f4f4d", "3b4538" -> highDark.takeUnless { foreground.containsMatchIn(name) } ?: outlineDark
    "707070" -> if (foreground.containsMatchIn(name)) outlineDark else borderDark
    "ebe2d7", "ead0ad" -> if (!foreground.containsMatchIn(name) && control.containsMatchIn(name)) accent(200) else textDark
    "f2f2f2", "ebebeb" -> textDark
    "cfccc9", "c2c7cc" -> subtextDark
    "8e8e97", "ababb0" -> outlineDark
    "409970", "3f8363", "377458", "409d69", "00635d", "7fb1ae", "c69259", "825445", "69c5d2", "c0d9d6", "80cbc4" -> accent(200)
    "bdebf0" -> accent(100)
    "2b7548", "259949" -> accent(500)
    "382110" -> accent(200).takeIf { control.containsMatchIn(name) }
    // Text on the Want to Read button, whose fill is a pale accent in the dark theme.
    "ffffff" -> accent(800).takeIf { Regex("(?i)text.*wtr").containsMatchIn(name) }
    else -> null
}

/** The page-loaded callback of the client behind every WebView screen. */
private object WebPageFinishedFingerprint : Fingerprint(
    definingClass = "Lcom/goodreads/kindle/ui/fragments/WebViewFragment\$createWebViewClient\$1;",
    name = "onPageFinished",
    parameters = listOf("Landroid/webkit/WebView;", "Ljava/lang/String;"),
    returnType = "V",
)

/**
 * Goodreads draws almost everything from the color tokens in `colors.xml`, most of them aliases of a small beige,
 * gray and green palette. Each color is resolved to its value in both themes and, when that value is part of the
 * palette, replaced with the Material 3 role of the wallpaper palette. The More menu icons carry the tan accent as a
 * literal, so they are pointed at a themed color.
 */
private val materialYouResourcePatch = resourcePatch {
    execute {
        fun colors(path: String): Map<String, String> = document(path).use { xml ->
            val nodes = xml.getElementsByTagName("color")
            (0 until nodes.length).map { nodes.item(it) as Element }
                .associate { it.getAttribute("name") to it.textContent.trim() }
        }

        val light = colors("res/values/colors.xml")
        val dark = light + colors("res/values-night/colors.xml")

        /** Follows `@color/` aliases to the literal or framework color behind [value]. */
        fun resolve(value: String, theme: Map<String, String>): String =
            if (value.startsWith("@color/")) theme[value.removePrefix("@color/")]?.let { resolve(it, theme) } ?: value else value

        /** The `rrggbb` of an opaque literal, or null for translucent colors and references. */
        fun opaque(value: String): String? = value.lowercase().removePrefix("#").let {
            when {
                !value.startsWith("#") -> null
                it.length == 3 -> it.map { digit -> "$digit$digit" }.joinToString("")
                it.length == 6 -> it
                it.length == 8 && it.startsWith("ff") -> it.drop(2)
                else -> null
            }
        }

        val v31 = mutableMapOf<String, String>()
        val v34 = mutableMapOf<String, String>()
        val night31 = mutableMapOf<String, String>()
        val night34 = mutableMapOf<String, String>()
        light.keys.filterNot { kept.containsMatchIn(it) }.forEach { name ->
            val day = resolve(light.getValue(name), light)
            val night = resolve(dark.getValue(name), dark)
            val dayRole = opaque(day)?.let { lightRole(name, it) }
            val nightRole = opaque(night)?.let { darkRole(name, it) }
            if (dayRole == null && nightRole == null) return@forEach

            // A night device falls back to values-v31 for colors without a night entry, so both themes are written.
            v31[name] = dayRole?.v31 ?: day.removePrefix("@android:color/")
            v34[name] = dayRole?.v34 ?: day.removePrefix("@android:color/")
            night31[name] = nightRole?.v31 ?: night.removePrefix("@android:color/")
            night34[name] = nightRole?.v34 ?: night.removePrefix("@android:color/")
        }
        if (v31.size < 100) throw PatchException("Goodreads: only ${v31.size} brand colors found in colors.xml.")

        listOf("values-v31" to v31, "values-v34" to v34, "values-night-v31" to night31, "values-night-v34" to night34)
            .forEach { (directory, values) -> writeColors(directory, values) }

        // The Want to Read button hardcodes white, which is unreadable on the dark theme's pale accent.
        val wtr = "res/layout/wtr_readstatusview.xml"
        decode(wtr)
        val button = get(wtr)
        val layout = button.readText()
        if ("\"@android:color/white\"" !in layout) throw PatchException("Goodreads: no white Want to Read text in $wtr.")
        button.writeText(layout.replace("\"@android:color/white\"", "\"@color/colorTextButtonWtrBase\""))

        // The profile's Settings pencil is a teal bitmap, so it is swapped for the app's vector pencil and tinted.
        val profile = "res/layout/profile_info_section.xml"
        decode(profile)
        document(profile).use { xml ->
            val buttons = xml.getElementsByTagName("Button")
            val pencil = (0 until buttons.length).map { buttons.item(it) as Element }
                .singleOrNull { it.getAttribute("android:drawableStart") == "@drawable/ic_teal_edit" }
                ?: throw PatchException("Goodreads: no teal pencil in $profile.")
            pencil.setAttribute("android:drawableStart", "@drawable/icn_pencil_24")
            pencil.setAttribute("android:drawableTint", "@color/colorTextActionSecondaryBase")
        }

        decode("res/drawable*/icn_*.xml")
        val icons = get("res").listFiles().orEmpty().filter { it.name.startsWith("drawable") }
            .flatMap { it.listFiles().orEmpty().toList() }
            .filter { it.name.startsWith("icn_") && it.extension == "xml" }
        val tan = Regex("\"#(?:ff)?c69259\"", RegexOption.IGNORE_CASE)
        val themed = icons.count { file ->
            val text = file.readText()
            tan.containsMatchIn(text).also { if (it) file.writeText(text.replace(tan, "\"@color/more_menu_icon_brown\"")) }
        }
        if (themed == 0) throw PatchException("Goodreads: no More menu icons with the tan accent.")
    }
}

@Suppress("unused")
val materialYouPatch = patch(
    name = "Material You",
    description = "Uses your wallpaper's colors (Android 12+).",
    default = true,
) {
    compatibleWith(COMPATIBILITY_GOODREADS)
    category("Theme")
    dependsOn(materialYouResourcePatch)
    extendWith("extensions/extension.mpe")

    execute {
        WebPageFinishedFingerprint.method.addInstructions(
            0,
            "invoke-static { p1 }, Lapp/fakh/extension/goodreads/WebColors;->apply(Landroid/webkit/WebView;)V",
        )
    }
}
