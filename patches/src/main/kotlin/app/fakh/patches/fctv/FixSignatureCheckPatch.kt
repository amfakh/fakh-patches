/*
 * Copyright 2026 amfakh
 * SPDX-License-Identifier: GPL-3.0-only
 */

package app.fakh.patches.fctv

import app.fakh.patches.fctv.shared.Constants.COMPATIBILITY_FCTV
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch

private val signatureCheck = Fingerprint(
    definingClass = "Lcom/rblive/common/utils/SignatureUtils;",
    name = "getSignature",
    returnType = "Z",
    parameters = listOf("Landroid/content/Context;"),
)

@Suppress("unused")
val fixSignatureCheckPatch = bytecodePatch(
    name = "Fix app startup",
    description = "Allows the app to start when it is signed with the Morphe Manager key.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_FCTV)
    category("Fix")

    execute {
        signatureCheck.method.addInstructions(0, "const/4 v0, 0x1\nreturn v0")
    }
}
