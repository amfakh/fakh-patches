/*
 * Copyright 2026 amfakh
 * SPDX-License-Identifier: GPL-3.0-only
 */

package app.fakh.patches.fctv

import app.fakh.patches.fctv.shared.Constants.COMPATIBILITY_FCTV
import app.fakh.patches.shared.firebase.firebaseManifestPatch
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch

private val postEvent = Fingerprint(
    definingClass = "Lcom/rblive/common/utils/GA;",
    name = "postEvent",
    returnType = "V",
    parameters = listOf("Ljava/lang/String;", "Landroid/os/Bundle;"),
)

@Suppress("unused")
val disableAnalyticsPatch = bytecodePatch(
    name = "Disable analytics",
    description = "Stops the app's Google Analytics events and disables Firebase analytics initialization.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_FCTV)
    category("Privacy")
    dependsOn(firebaseManifestPatch())

    execute {
        postEvent.method.addInstructions(0, "return-void")
    }
}
