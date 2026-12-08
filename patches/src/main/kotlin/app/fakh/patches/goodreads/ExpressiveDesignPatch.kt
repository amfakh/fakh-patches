/*
 * Copyright 2026 amfakh
 * SPDX-License-Identifier: GPL-3.0-only
 */

package app.fakh.patches.goodreads

import app.fakh.patches.goodreads.shared.Constants.COMPATIBILITY_GOODREADS
import app.fakhradio.patches.shared.setElementAttributes
import app.fakhradio.patches.shared.setResourceValues
import app.fakhradio.patches.shared.setStyleItem
import app.fakhradio.patches.shared.writeResourceFile
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourcePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import org.w3c.dom.Element

private const val ANDROID = "xmlns:android=\"http://schemas.android.com/apk/res/android\""

/** Card fill: a color one step off the page in both of the app's themes. */
private const val CARD = "@color/colorBackgroundAlt"

/** A filled card without an outline, with [padding] (a `<padding>` element, or nothing) around its content. */
private fun card(padding: String) =
    """<shape $ANDROID><solid android:color="$CARD" /><corners android:radius="20dp" />$padding</shape>"""

/** The boxed feed card, whose outer layer only pads it from the screen edges. */
private fun boxedCard(top: String, bottom: String) =
    """<layer-list $ANDROID>
    <item><shape><padding android:left="@dimen/boxed_padding_outside" android:right="@dimen/boxed_padding_outside" /></shape></item>
    <item><shape><solid android:color="$CARD" /><corners android:radius="20dp" />
        <padding android:top="@dimen/$top" android:bottom="@dimen/$bottom" /></shape></item>
</layer-list>"""

/** A bottom sheet with the extra large top corners. */
private fun sheet(color: String) =
    """<shape $ANDROID><solid android:color="@color/$color" /><corners android:topLeftRadius="28dp" android:topRightRadius="28dp" /></shape>"""

private val drawables = mapOf(
    // The search bar: a filled pill.
    "search_bar_bg" to
        """<shape $ANDROID><solid android:color="@color/colorBackgroundSpoilerTooltipBase" /><corners android:radius="28dp" /></shape>""",
    "update_card_background" to
        """<layer-list $ANDROID>
    <item><shape><padding android:bottom="@dimen/spacing_small" /><solid android:color="@color/colorBackgroundBodyBase" /></shape></item>
    <item android:left="8dp" android:right="8dp"><shape><solid android:color="$CARD" /><corners android:radius="20dp" /></shape></item>
</layer-list>""",
    "card_background" to boxedCard("boxed_padding_inside_top", "boxed_padding_inside_left"),
    "card_background_new_updates" to boxedCard("boxed_padding_inside_top_small", "boxed_padding_inside_left_small"),
    "flat_card_background" to card(""),
    "rec_card_background" to card("""<padding android:top="@dimen/rec_card_padding" android:bottom="@dimen/rec_card_padding" />"""),
    // A tag with books, which My Books draws as selected: a filled chip without the outline.
    "shelf_chip_background_selected" to
        """<shape $ANDROID><solid android:color="@color/colorBackgroundTagSelectorBase" /><corners android:radius="@dimen/rounded_corner_tag_radius" /></shape>""",
    "bg_bottom_sheet_dialog" to sheet("colorBackgroundBodyBase"),
    "bg_buy_button_bottom_sheet" to sheet("bottom_sheet_color"),
    "bg_pre_release_bottom_sheet" to sheet("bottom_sheet_color"),
)

/** The setup of the cover widget the lists, shelves and feed use. */
private object CoverWidgetInitFingerprint : Fingerprint(
    definingClass = "Lcom/goodreads/kindle/ui/widgets/ProgressImageView;",
    name = "init",
    returnType = "V",
)

/** The setup of the book cover widget, which replaces the plain widget's setup. */
private object BookCoverWidgetInitFingerprint : Fingerprint(
    definingClass = "Lcom/goodreads/kindle/ui/widgets/BookProgressView;",
    name = "init",
    returnType = "V",
)

/** Loads the large cover at the top of a book page, which is a plain ImageView. */
private object BookPageCoverFingerprint : Fingerprint(
    definingClass = "Lcom/goodreads/kindle/ui/sections/BookHeaderSection;",
    name = "setupBookImage",
    returnType = "V",
)

private val expressiveResourcePatch = resourcePatch {
    execute {
        drawables.forEach { (name, xml) ->
            decode("res/drawable/$name.xml")
            writeResourceFile("drawable/$name.xml", """<?xml version="1.0" encoding="utf-8"?>$xml""")
        }

        // The search bar has a night copy with a white outline.
        decode("res/drawable-night/search_bar_bg.xml")
        writeResourceFile("drawable-night/search_bar_bg.xml", """<?xml version="1.0" encoding="utf-8"?>${drawables.getValue("search_bar_bg")}""")

        document("res/values/dimens.xml").use {
            setResourceValues(
                it,
                "dimen",
                mapOf(
                    "rounded_corner_radius" to "20dp",
                    "outline_button_radius" to "24dp",
                    "genre_rounded_corner_radius" to "20dp",
                    "card_view_radius" to "16dp",
                    // The short Material 3 Expressive navigation bar, which still fits the pill and the label.
                    "design_bottom_navigation_height" to "64dp",
                ),
            )
        }

        // The app's 14sp tab labels do not fit under the pill in the short bar.
        document("res/values/styles.xml").use {
            setStyleItem(it, "BottomNavigationView.Active", "android:textSize", "12sp")
            setStyleItem(it, "BottomNavigationView.InActive", "android:textSize", "12sp")
        }

        decode("res/layout/*.xml")

        // The list and section dividers are bitmaps with a white line that glares on a dark page.
        val bitmapDivider = Regex("@drawable/bg_section_quiet_(top|bottom)_divider")
        val divided = get("res/layout").listFiles().orEmpty().filter { bitmapDivider.containsMatchIn(it.readText()) }
        if (divided.isEmpty()) throw PatchException("Goodreads: no section dividers found in the layouts.")
        divided.forEach { it.writeText(it.readText().replace(bitmapDivider, "@android:color/transparent")) }

        document("res/values/styles.xml").use {
            setStyleItem(it, "Gr.List", "android:divider", "@android:color/transparent")
            setStyleItem(it, "bottom_divider", "android:background", "@android:color/transparent")
            setStyleItem(it, "Widget.Material3.BottomNavigationView.ActiveIndicator", "android:color", "@color/colorBackgroundTagSelectorBase")
        }

        decode("res/layout/searchbar.xml")
        document("res/layout/searchbar.xml").use {
            setElementAttributes(it, "LinearLayout", mapOf("android:minHeight" to "48dp"))
        }

        // The Home banners are painted by code on a child, so their rounded corners come from clipping the root.
        decode("res/layout/cta_banner_item_view.xml")
        document("res/layout/cta_banner_item_view.xml").use {
            setElementAttributes(
                it,
                "androidx.constraintlayout.widget.ConstraintLayout",
                mapOf(
                    "android:background" to "@drawable/flat_card_background",
                    "android:clipToOutline" to "true",
                    "android:padding" to "0dp",
                ),
            )
        }

        // My Books: every shelf is a card, spaced apart instead of divided.
        decode("res/layout/legacy_shelves_item.xml")
        document("res/layout/legacy_shelves_item.xml").use {
            setElementAttributes(
                it,
                "androidx.constraintlayout.widget.ConstraintLayout",
                mapOf(
                    "android:background" to "@drawable/flat_card_background",
                    "android:clipToOutline" to "true",
                    "android:paddingLeft" to "12dp",
                    "android:paddingTop" to "12dp",
                    "android:paddingRight" to "12dp",
                    "android:paddingBottom" to "11dp",
                    "android:layout_marginStart" to "12dp",
                    "android:layout_marginEnd" to "12dp",
                    "android:layout_marginBottom" to "8dp",
                ),
            )
            setElementAttributes(it, "View", mapOf("android:background" to "@android:color/transparent"))
        }

        // The covers of an empty shelf are beige blocks in both themes, so they take surface colors.
        val placeholders = listOf("colorBackgroundSpoilerTooltipBase", "colorBackgroundDivider", "colorBackgroundSpoilerTooltipBase")
        decode("res/values/arrays.xml")
        document("res/values/arrays.xml").use { xml ->
            val arrays = xml.getElementsByTagName("array")
            val preview = (0 until arrays.length).map { arrays.item(it) as Element }
                .singleOrNull { it.getAttribute("name") == "preview_default" }
                ?: throw PatchException("Goodreads: no empty shelf covers in arrays.xml.")
            val items = preview.getElementsByTagName("item")
            if (items.length != placeholders.size) throw PatchException("Goodreads: expected ${placeholders.size} empty shelf covers.")
            placeholders.forEachIndexed { index, color -> items.item(index).textContent = "@color/$color" }
        }
        // Its plus sign is white, which would vanish on the light theme's surface.
        decode("res/layout/book_preview.xml")
        val preview = get("res/layout/book_preview.xml")
        val add = "android:id=\"@id/add_image\""
        if (add !in preview.readText()) throw PatchException("Goodreads: no add sign on the shelf preview.")
        preview.writeText(preview.readText().replace(add, "$add android:tint=\"@color/colorTextDefault\""))

        decode("res/layout/main_activity.xml")
        document("res/layout/main_activity.xml").use {
            setElementAttributes(
                it,
                "com.google.android.material.bottomnavigation.BottomNavigationView",
                mapOf(
                    "app:itemActiveIndicatorStyle" to "@style/Widget.Material3.BottomNavigationView.ActiveIndicator",
                    "app:itemBackground" to "@null",
                    "app:itemPaddingTop" to "6dp",
                    "app:itemPaddingBottom" to "6dp",
                ),
            )
        }
    }
}

@Suppress("unused")
val expressiveDesignPatch = patch(
    name = "Material 3 Expressive",
    description = "Rounds cards, covers, buttons and sheets, fills the search bar, marks the open tab with a pill and turns My Books shelves into cards.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_GOODREADS)
    category("Theme")
    dependsOn(expressiveResourcePatch)
    extendWith("extensions/extension.mpe")

    execute {
        listOf(CoverWidgetInitFingerprint, BookCoverWidgetInitFingerprint).forEach { fingerprint ->
            val init = fingerprint.method
            // The image view is rounded as the widget stores it, since the parameter registers are reused by then.
            val store = init.implementation!!.instructions.indexOfFirst { it.opcode == Opcode.IPUT_OBJECT }
            if (store < 0) throw PatchException("Goodreads: a cover widget no longer stores its image view.")
            val image = (init.implementation!!.instructions.elementAt(store) as OneRegisterInstruction).registerA
            init.addInstructions(
                store + 1,
                "invoke-static/range { v$image .. v$image }, Lapp/fakh/extension/goodreads/Covers;->round(Landroid/view/View;)V",
            )
        }
        BookPageCoverFingerprint.method.addInstructions(
            0,
            "invoke-static/range { p1 .. p1 }, Lapp/fakh/extension/goodreads/Covers;->round(Landroid/view/View;)V",
        )
    }
}
