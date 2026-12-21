/*
 * Copyright 2026 amfakh
 * SPDX-License-Identifier: GPL-3.0-only
 */

package app.fakh.patches.apkpure

import app.fakh.patches.apkpure.shared.Constants.COMPATIBILITY_APKPURE
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch

/** Called when a page opens: asks the server for the floating promo of that page (a prize wheel, for one) and shows it. */
private val pendantPageFingerprint = Fingerprint(
    definingClass = "Lcom/apkpure/aegon/pendant/PendantFloatingView;",
    name = "c",
    returnType = "V",
)

@Suppress("unused")
val hideFloatingPromoPatch = bytecodePatch(
    name = "Hide floating promo",
    description = "Removes the floating promo, such as the prize wheel, from the Store.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_APKPURE)
    category("Ads")

    execute {
        pendantPageFingerprint.method.addInstructions(0, "return-void")
    }
}
