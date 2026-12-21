/*
 * Copyright 2026 amfakh
 * SPDX-License-Identifier: GPL-3.0-only
 */

package app.fakh.patches.apkpure

import app.fakh.patches.apkpure.shared.Constants.COMPATIBILITY_APKPURE
import app.fakh.patches.apkpure.shared.hideAppCardOnBind
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.bytecodePatch

/** Binds the "Choose categories that interests you to start your exploration" card on the Store. */
private val exploringCardBindFingerprint = Fingerprint(
    definingClass = "Lcom/apkpure/aegon/app/newcard/impl/ExplorationEnterCategorySelectCard;",
    name = "g",
)

@Suppress("unused")
val hideExploringCardPatch = bytecodePatch(
    name = "Hide Exploring card",
    description = "Removes the \"Choose categories\" card that starts the Exploring game recommendations.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_APKPURE)
    category("Ads")

    execute {
        hideAppCardOnBind(exploringCardBindFingerprint, collapse = true)
    }
}
