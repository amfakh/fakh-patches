/*
 * Copyright 2026 amfakh
 * SPDX-License-Identifier: GPL-3.0-only
 */

package app.fakh.extension.moovit;

import android.content.Context;
import android.util.Log;
import android.view.View;

import app.fakh.extension.shared.AppMetaData;
import app.fakh.extension.shared.Features;
import app.fakh.extension.shared.HostedScreens;

/**
 * The map Moovit draws with, picked in Fakh Patches: its own OpenStreetMap map, or Google Maps with the user's API key.
 * Google rejects Moovit's own key in a resigned app.
 */
@SuppressWarnings("unused")
public final class MapSettings {
    private static final String TAG = "FakhMaps";
    static final String GOOGLE = "map_google";
    static final String KEY = "google_maps_api_key";
    static final String PLACES = "google_places_new";
    static final String PHOTON = "photon_places";

    /** Whether this process runs on Google Maps. Read once, since a change applies after a restart. */
    private static Boolean google;

    private MapSettings() {
    }

    /** Whether the app keeps Google Maps and its own screens. */
    static synchronized boolean google() {
        if (google == null) google = chosen();
        return google;
    }

    private static boolean chosen() {
        return Features.value(GOOGLE, false) && !Features.text(KEY, "").isEmpty();
    }

    /** Hands the user's key to Google Maps, which reads it from the manifest. Called first in Application.onCreate. */
    public static void start(Context application) {
        try {
            if (google()) AppMetaData.set(application, "com.google.android.geo.API_KEY", Features.text(KEY, ""));
        } catch (Exception e) {
            Log.w(TAG, "Could not set the Google Maps API key", e);
        }
    }

    /** Whether search takes place suggestions from Google with the user's key. */
    private static boolean places() {
        return google() && Features.value(PLACES, false);
    }

    /** Whether search takes place suggestions from OpenStreetMap, in place of Google's. */
    public static boolean photon() {
        return !google() && Features.value(PHOTON, false);
    }

    /** The answer to use in place of {@code configured}, what the server's configuration says about a Google search feature. */
    public static boolean placesFlag(boolean configured) {
        return configured || places() || photon();
    }

    /**
     * The API key for a request to {@code target}, its Uri or connection. Only place searches get the user's key, not
     * the requests that locate the phone from nearby Wi-Fi and cell towers.
     */
    public static String placesKey(Object target, String key) {
        String address = String.valueOf(target);
        return places() && (address.contains("places.googleapis.com") || address.contains("/maps/api/geocode/"))
                ? Features.text(KEY, key) : key;
    }

    /** The map implementation to use in place of {@code type}, a MapImplType. */
    public static Object mapType(Object type) {
        if (google() || type == null) return type;
        for (Object each : ((Enum<?>) type).getDeclaringClass().getEnumConstants()) {
            if (((Enum<?>) each).name().equals("NUTITEQ")) return each;
        }
        return type;
    }

    /** Makes the Fakh Patches row of Moovit's side menu open its page. */
    public static void attach(View menu) {
        View row = menu.findViewWithTag("fakh_patches");
        if (row == null) return;
        row.setOnClickListener(view -> view.getContext().startActivity(HostedScreens.intent(view.getContext(), FakhPatchesActivity.class)));
    }
}
