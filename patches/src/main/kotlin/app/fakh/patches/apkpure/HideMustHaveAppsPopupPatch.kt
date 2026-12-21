/*
 * Copyright 2026 amfakh
 * SPDX-License-Identifier: GPL-3.0-only
 */

package app.fakh.patches.apkpure

import app.fakh.patches.apkpure.shared.Constants.COMPATIBILITY_APKPURE
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.morphe.patcher.string
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction

/** The popup queue's callback that builds the "Must-Have Apps" dialog and shows it, logging this message if that fails. */
private val showRecommendPopupFingerprint = Fingerprint(
    filters = listOf(string("show recommendInstallPopUp error,")),
)

@Suppress("unused")
val hideMustHaveAppsPopupPatch = patch(
    name = "Hide Must-Have Apps popup",
    description = "Removes the \"Must-Have Apps\" popup that offers a list of apps to install.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_APKPURE)
    category("Ads")

    execute {
        val method = showRecommendPopupFingerprint.method
        val shows = method.instructions.withIndex().filter { (_, instruction) ->
            instruction.opcode == Opcode.INVOKE_VIRTUAL &&
                (instruction as ReferenceInstruction).reference.toString().endsWith("->show()V")
        }.map { it.index }
        if (shows.size != 1) throw PatchException("APKPure: expected 1 show() in the Must-Have Apps popup, found ${shows.size}")
        method.replaceInstruction(shows.single(), "nop")
    }
}
