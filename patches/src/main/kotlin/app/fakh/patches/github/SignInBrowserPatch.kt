/*
 * Copyright 2026 amfakh
 * SPDX-License-Identifier: GPL-3.0-only
 */

package app.fakh.patches.github

import app.fakh.patches.github.shared.Constants.COMPATIBILITY_GITHUB
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.smali.ExternalLabel
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

/**
 * The constructor of the class that picks the browser for sign-in (AppAuth's browser selector). R8 renames it, so it is
 * found by the Custom Tabs service action and the log line it prints when it cannot bind to one.
 */
private object BrowserSelectorFingerprint : Fingerprint(
    strings = listOf("android.support.customtabs.action.CustomTabsService", "Unable to bind custom tabs service"),
    custom = { method, _ -> method.name == "<init>" },
)

@Suppress("unused")
val signInBrowserPatch = patch(
    name = "Fix sign-in without a browser",
    description = "Lets GitHub sign in open the login page in the phone's default link handler when it finds no browser, " +
        "instead of showing \"Unable to sign in. We recommend installing a browser\".",
    default = true,
) {
    compatibleWith(COMPATIBILITY_GITHUB)
    category("Feature")
    extendWith("extensions/extension.mpe")

    execute {
        val method = BrowserSelectorFingerprint.method
        val instructions = method.instructions.toList()

        // The selector stores the browser it found, or null, in a field and returns if it is null or has no Custom Tabs.
        val store = instructions.indices.firstOrNull { index ->
            val instruction = instructions[index]
            val next = instructions.getOrNull(index + 1)
            instruction.opcode == Opcode.IPUT_OBJECT && next?.opcode == Opcode.IF_EQZ &&
                (instruction as TwoRegisterInstruction).registerA == (next as OneRegisterInstruction).registerA
        } ?: throw PatchException("GitHub: the browser store in the browser selector not found")
        val browserRegister = (instructions[store] as TwoRegisterInstruction).registerA

        // The browser class is the one whose constructor takes a package and whether it has Custom Tabs.
        val browserType = instructions.take(store)
            .mapNotNull { (it as? ReferenceInstruction)?.reference as? MethodReference }
            .firstOrNull { it.name == "<init>" && it.parameterTypes == listOf("Landroid/content/pm/PackageInfo;", "Z") }
            ?.definingClass
            ?: throw PatchException("GitHub: the browser class in the browser selector not found")

        method.addInstructionsWithLabels(
            store,
            """
                if-nez v$browserRegister, :found
                const-class v$browserRegister, $browserType
                invoke-static { v$browserRegister }, Lapp/fakh/extension/github/BrowserFallback;->stub(Ljava/lang/Class;)Ljava/lang/Object;
                move-result-object v$browserRegister
                check-cast v$browserRegister, $browserType
            """,
            ExternalLabel("found", method.getInstruction(store)),
        )
    }
}
