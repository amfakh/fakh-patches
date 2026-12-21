/*
 * Copyright 2026 amfakh
 * SPDX-License-Identifier: GPL-3.0-only
 */

package app.fakh.patches.apkpure

import app.fakh.patches.apkpure.shared.Constants.COMPATIBILITY_APKPURE
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import org.w3c.dom.Element

/** The promo blocks of the Me page, as the layout that holds each one and its id. */
private val promoBlocks = listOf(
    "my_page_business.xml" to "@id/my_page_game_loop_ll",
    "fragment_main_myseif.xml" to "@id/telegram_enter_card",
).flatMap { (file, id) -> listOf("res/layout", "res/layout-v22").map { "$it/$file" to id } }

@Suppress("unused")
val hideMePromosPatch = resourcePatch(
    name = "Hide Me page promos",
    description = "Removes the Game Discount banner and the APKPure Telegram channel card from the Me page.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_APKPURE)
    category("Ads")

    execute {
        // The page may show a block again in code, so it is also given no height, which clips what it holds.
        promoBlocks.forEach { (path, id) ->
            decode(path)
            document(path).use { xml ->
                val nodes = xml.getElementsByTagName("*")
                val block = (0 until nodes.length).map { nodes.item(it) as Element }
                    .singleOrNull { it.getAttribute("android:id") == id }
                    ?: throw PatchException("APKPure: $id was not found in $path.")
                block.setAttribute("android:visibility", "gone")
                block.setAttribute("android:layout_height", "0dp")
            }
        }
    }
}
