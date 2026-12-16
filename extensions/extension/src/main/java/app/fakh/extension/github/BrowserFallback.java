/*
 * Copyright 2026 amfakh
 * SPDX-License-Identifier: GPL-3.0-only
 */

package app.fakh.extension.github;

import android.content.pm.PackageInfo;
import android.content.pm.Signature;

import java.lang.reflect.Constructor;

/**
 * Stands in for the browser GitHub's sign-in could not find, so the login page opens in whatever the system picks for a
 * link instead of the "Unable to sign in" toast. The app only accepts a browser that lists http and https in one intent
 * filter, so a link handler that is the only "browser" on the phone is skipped.
 */
@SuppressWarnings("unused")
public final class BrowserFallback {
    private BrowserFallback() {
    }

    /**
     * Builds the app's browser description for a browser without a package and without Custom Tabs, which makes the
     * sign-in intent a plain VIEW with no package set.
     *
     * @param browserClass the class of the app's browser description
     * @return a new browser description, or null if it could not be built
     */
    @SuppressWarnings("deprecation")
    public static Object stub(Class<?> browserClass) {
        try {
            PackageInfo info = new PackageInfo();
            info.signatures = new Signature[0];
            info.versionName = "";
            Constructor<?> constructor = browserClass.getDeclaredConstructor(PackageInfo.class, boolean.class);
            constructor.setAccessible(true);
            return constructor.newInstance(info, false);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }
}
