/*
 * Copyright 2026 amfakh
 * SPDX-License-Identifier: GPL-3.0-only
 */

package app.fakh.patches.apkpure

import app.fakh.patches.apkpure.shared.Constants.COMPATIBILITY_APKPURE
import app.fakh.patches.apkpure.shared.hideAppCardOnBind
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.bytecodePatch

/** Binds the "APKPure Channel" Telegram card wherever the server places it (home, app pages, lists). */
private val telegramCardBindFingerprint = Fingerprint(
    definingClass = "Lcom/apkpure/aegon/app/newcard/impl/TelegramEnterCard;",
    name = "g",
)

@Suppress("unused")
val hideTelegramCardPatch = bytecodePatch(
    name = "Hide Telegram channel card",
    description = "Removes the APKPure Telegram channel card from every page.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_APKPURE)
    category("Ads")

    execute {
        hideAppCardOnBind(telegramCardBindFingerprint, collapse = true)
    }
}
