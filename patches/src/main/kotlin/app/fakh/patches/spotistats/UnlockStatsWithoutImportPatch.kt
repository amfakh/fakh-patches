/*
 * Copyright 2026 amfakh
 * SPDX-License-Identifier: GPL-3.0-only
 */

package app.fakh.patches.spotistats

import app.fakh.patches.spotistats.shared.Constants.COMPATIBILITY_SPOTISTATS
import app.fakh.patches.spotistats.shared.DartAot
import app.fakh.patches.spotistats.shared.exact
import app.fakh.patches.spotistats.shared.free
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch

private const val NOP = 0xD503201F.toInt()

/** `add x0, x22, #0x20`: loads Dart's `true`. */
private const val LOAD_TRUE = 0x910082C0.toInt()

/** `add x0, x22, #0x30`: loads Dart's `false`. */
private const val LOAD_FALSE = 0x9100C2C0.toInt()

/** `hasImported = (json['hasImported'] as bool?) ?? false` in `_$UserPrivateFromJson` and `_$UserPublicFromJson`. */
private val HAS_IMPORTED_FROM_JSON = listOf(
    exact("91404f62"), // r2 = "hasImported"
    exact("f947d442"),
    exact("9112301e"),
    exact("f87e7abe"),
    exact("d63f03c0"), // json[key]
    exact("aa0003e3"),
    exact("aa1603e2"),
    exact("aa1603e1"),
    exact("f81e83a3"),
    exact("d2800784"),
    exact("36000060"),
    exact("f85ff004"),
    exact("d34c7c84"),
    exact("f100fc9f"),
    exact("540000c0"),
    exact("91402b68"),
    exact("f9400108"),
    exact("91405363"),
    free("f9409863", 0xFFC003FF), // the pool slot of the bool type, per call site
    free("97fa6957", 0xFC000000), // the type check stub
    exact("f85e83a0"),
    exact("6b16001f"), // cmp w0, w22 (null)
    exact("54000041"), // b.ne +8
    exact("9100c2c0"), // r0 = false
    exact("f85f83a4"),
    exact("f85f03a3"),
    exact("b8023060"), // r3.hasImported = r0
)

/**
 * `'hasImported': user.hasImported` in `_$UserPrivateToJson` and `_$UserPublicToJson`. Every settings change sends the
 * profile to the server (`PUT v1/me`), so [reportServiceImport] replaces the forced value there.
 */
private val HAS_IMPORTED_TO_JSON = listOf(
    exact("91404f70"), // r16 = "hasImported"
    exact("f947d610"),
    exact("b8047050"),
    exact("b8423060"), // r0 = user.hasImported
    exact("8b1c8000"), // decompress r0
    exact("f9404b50"),
    exact("6b10001f"),
    free("54001d60", 0xFF00001F), // late field not set
    exact("b804b040"), // json value = r0
)

/**
 * `hasRequiredInfo`: `if (user.spotifyAuth.imported) imported = true`. The Stats screen and others ask this function, which
 * reads the flag of the connected service instead of `hasImported`.
 */
private val SERVICE_IMPORTED_CHECK = listOf(
    exact("b842b061"), // r1 = spotifyAuth.imported
    exact("8b1c8021"),
    exact("f9404b50"),
    exact("6b10003f"),
    free("540011e0", 0xFF00001F), // late field not set
    exact("37200041"), // tbnz w1, #4: not imported
    exact("910082c2"), // imported = true
    exact("f85d83a1"),
)

private const val EXPECTED_SITES = 2

/**
 * Rewrites the `hasImported` value at [site], a match of [HAS_IMPORTED_TO_JSON], to
 * `user.spotifyAuth == null ? false : user.spotifyAuth.imported`, which holds what the server said. The null case goes to
 * the "late field not set" error path, which nothing else reaches.
 */
private fun DartAot.reportServiceImport(site: Int) {
    val unsetBranch = read(site + 7 * 4)
    val unsetPath = site + 7 * 4 + (unsetBranch shr 5 and 0x7FFFF) * 4
    val store = site + 8 * 4

    write(site + 3 * 4, 0xB844F060.toInt()) // ldur w0, [x3, #0x4f]: r0 = user.spotifyAuth
    write(site + 4 * 4, 0x8B1C8000.toInt()) // decompress r0
    write(site + 5 * 4, 0x6B16001F) // cmp w0, w22 (null)
    write(site + 6 * 4, unsetBranch + (1 shl 5)) // b.eq to the same target, from one instruction earlier
    write(site + 7 * 4, 0xB842B000.toInt()) // ldur w0, [x0, #0x2b]: r0 = r0.imported
    write(unsetPath, LOAD_FALSE)
    write(unsetPath + 4, 0x14000000 or ((store - unsetPath - 4) / 4 and 0x3FFFFFF)) // b store
}

@Suppress("unused")
val spotistatsUnlockStatsWithoutImportPatch = patch(
    name = "Unlock stats without import",
    description = "Opens the stats, stream and minute sorting and custom date ranges without an imported streaming " +
        "history. They only count the streams stats.fm has synced. Needs \"Unlock top albums\". Warning: stats.fm's " +
        "server can see an account without an import asking for these stats.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_SPOTISTATS)
    category("Premium")

    execute {
        DartAot.edit { library ->
            val stores = library.find(HAS_IMPORTED_FROM_JSON)
            val reports = library.find(HAS_IMPORTED_TO_JSON)
            if (stores.size != EXPECTED_SITES || reports.size != EXPECTED_SITES) {
                throw PatchException(
                    "Expected $EXPECTED_SITES hasImported reads and writes in libapp.so, " +
                        "found ${stores.size} and ${reports.size}",
                )
            }
            stores.forEach {
                library.write(it + 22 * 4, NOP)
                library.write(it + 23 * 4, LOAD_TRUE)
            }
            reports.forEach { library.reportServiceImport(it) }

            val check = library.find(SERVICE_IMPORTED_CHECK)
            if (check.size != 1) throw PatchException("Expected 1 imported check in libapp.so, found ${check.size}")
            library.write(check.single() + 5 * 4, NOP)
        }
    }
}
