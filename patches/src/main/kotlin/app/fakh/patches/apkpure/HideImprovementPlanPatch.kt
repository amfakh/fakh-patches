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

/** The callback that shows the "User Experience Improvement Plan" dialog; it stamps "join_improvement_plan" once it has. */
private val improvementPlanDialogFingerprint = Fingerprint(
    name = "invoke",
    parameters = listOf("Ljava/lang/Object;"),
    filters = listOf(string("join_improvement_plan")),
)

@Suppress("unused")
val hideImprovementPlanPatch = bytecodePatch(
    name = "Hide improvement plan dialog",
    description = "Removes the User Experience Improvement Plan dialog that asks to send Android device info.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_APKPURE)
    category("Privacy")

    execute {
        // Returning false tells the dialog queue that nothing was shown.
        improvementPlanDialogFingerprint.method.addInstructions(
            0,
            """
                sget-object v0, Ljava/lang/Boolean;->FALSE:Ljava/lang/Boolean;
                return-object v0
            """,
        )
    }
}
