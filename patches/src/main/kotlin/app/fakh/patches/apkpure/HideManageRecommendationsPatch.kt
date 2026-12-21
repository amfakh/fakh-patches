/*
 * Copyright 2026 amfakh
 * SPDX-License-Identifier: GPL-3.0-only
 */

package app.fakh.patches.apkpure

import app.fakh.patches.apkpure.shared.Constants.COMPATIBILITY_APKPURE
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.string

/** Builds the footer cards of the App Management tabs: "Weekly Recommend Apps" and the Telegram channel card. */
private val manageFooterCardsFingerprint = Fingerprint(
    returnType = "Ljava/util/ArrayList;",
    parameters = listOf("Ljava/util/List;", "J"),
    filters = listOf(string("telegram_enter_card")),
)

@Suppress("unused")
val hideManageRecommendationsPatch = bytecodePatch(
    name = "Hide app management recommendations",
    description = "Removes Weekly Recommend Apps and the APKPure Telegram channel card from the App Management tabs.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_APKPURE)
    category("Ads")

    execute {
        // An empty list means no footer card is added to the tab.
        manageFooterCardsFingerprint.method.addInstructions(
            0,
            """
                new-instance v0, Ljava/util/ArrayList;
                invoke-direct {v0}, Ljava/util/ArrayList;-><init>()V
                return-object v0
            """,
        )
    }
}
