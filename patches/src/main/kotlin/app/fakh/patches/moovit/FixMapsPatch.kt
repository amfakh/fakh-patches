/*
 * Copyright 2026 amfakh
 * SPDX-License-Identifier: GPL-3.0-only
 */

package app.fakh.patches.moovit

import app.fakh.patches.moovit.shared.Constants.COMPATIBILITY_MOOVIT
import app.fakh.patches.shared.printingStart
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.methodCall
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.smali.ExternalLabel
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference

private const val MAP_TYPE = "Lcom/moovit/map/MapImplType;"
private const val TRIP_PLAN_ARGS = "Lcom/moovit/feature/tripplan/TripPlanArgs;"
private const val TRIP_PLANNER = "Lapp/fakh/extension/moovit/ClassicTripPlanner;"
private const val STREET_VIEW = "Lapp/fakh/extension/moovit/StreetView;"
private const val LAT_LNG = "Lcom/google/android/gms/maps/model/LatLng;"

/** The one converter every entry to the Trip planner goes through, from the older screen's parameters to the new one's. */
private val tripPlanArgsFingerprint = Fingerprint(
    returnType = TRIP_PLAN_ARGS,
    parameters = listOf("Lcom/moovit/suggestedroutes/TripPlanParams;", "Landroid/content/Context;", "Z"),
    filters = listOf(methodCall(definingClass = TRIP_PLAN_ARGS, name = "<init>")),
)

private val tripPlanCreateFingerprint = Fingerprint(
    definingClass = "Lcom/moovit/feature/tripplan/TripPlanActivity;",
    name = "onCreate",
)

/** The screen the Street View photo on a route or a stop opens. Its state holds a marker with the position of the stop. */
private val streetViewCreateFingerprint = Fingerprint(
    definingClass = "Lcom/moovit/feature/streetview/ui/stopmap/StreetViewStopMapActivity;",
    name = "onCreate",
)

/**
 * `MapFragment` picks a map implementation, which the server's configuration sets to Google, and asks the factory
 * registry for it. Google rejects the app's API key when the APK is resigned, so the map stays blank.
 */
private val mapFactoryFingerprint = Fingerprint(
    definingClass = "Lcom/moovit/map/MapFragment;",
    filters = listOf(methodCall(parameters = listOf(MAP_TYPE))),
    custom = { method, _ -> method.name == "onCreate" },
)

@Suppress("unused")
val fixMapsPatch = bytecodePatch(
    name = "Fix maps",
    description = "Shows Moovit's own non-Google map and its older Trip planner screen, and opens Street View in Google " +
        "Maps, because Google Maps stays blank in the patched app.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_MOOVIT)
    category("Fix")
    extendWith("extensions/extension.mpe")

    execute {
        streetViewCreateFingerprint.method.addInstructions(0, "invoke-static { p0 }, $STREET_VIEW->await(Landroid/app/Activity;)V")
        val marker = printingStart("StreetViewStopMarker(stopId=").singleOrNull()
            ?: throw PatchException("Moovit: Street View stop marker not found")
        val constructor = mutableClassDefBy(marker).methods.single { it.name == "<init>" }
        val position = constructor.parameterTypes.indexOfFirst { it.toString() == LAT_LNG }
        if (position < 0 || constructor.parameterTypes.any { it.toString() == "J" || it.toString() == "D" }) {
            throw PatchException("Moovit: unexpected Street View stop marker constructor")
        }
        val register = "p${position + 1}"
        constructor.addInstructions(0, "invoke-static/range { $register .. $register }, $STREET_VIEW->open(Ljava/lang/Object;)V")

        tripPlanArgsFingerprint.method.addInstructions(0, "invoke-static { p0, p2 }, $TRIP_PLANNER->remember(Ljava/lang/Object;Z)V")
        val onCreate = tripPlanCreateFingerprint.method
        if (onCreate.instructions.first().opcode != Opcode.INVOKE_SUPER) {
            throw PatchException("Moovit: the Trip planner's onCreate does not start with super")
        }
        onCreate.addInstructionsWithLabels(
            1,
            """
                invoke-static { p0 }, $TRIP_PLANNER->open(Landroid/app/Activity;)Z
                move-result v0
                if-eqz v0, :stay
                return-void
            """,
            ExternalLabel("stay", onCreate.instructions.elementAt(1)),
        )

        val method = mapFactoryFingerprint.method
        val call = mapFactoryFingerprint.instructionMatches.first().index
        // The read of the chosen type right before the call gives the registers to overwrite it with.
        val read = method.instructions.take(call).lastOrNull {
            it.opcode == Opcode.IGET_OBJECT &&
                ((it as ReferenceInstruction).reference as FieldReference).type == MAP_TYPE
        } as? TwoRegisterInstruction ?: throw PatchException("Moovit: map type read not found")
        val field = (read as ReferenceInstruction).reference
        method.addInstructions(
            call,
            """
                sget-object v${read.registerA}, $MAP_TYPE->NUTITEQ:$MAP_TYPE
                iput-object v${read.registerA}, v${read.registerB}, $field
            """,
        )
    }
}
