/*
 * Copyright 2026 amfakh
 * SPDX-License-Identifier: GPL-3.0-only
 */

package app.fakh.extension.goodreads;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Fragment;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.util.SparseArray;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

import app.fakh.extension.shared.Features;
import app.fakh.extension.shared.I18n;
import app.fakh.extension.shared.RestartBar;

/**
 * Replaces the fonts the app bundles for its text (Proxima Nova and Copernicus) with a font file the user picks. Every
 * font resource is loaded by one ResourcesCompat.loadFont, which asks {@link #override} first. The icon and
 * handwriting fonts the app loads from its assets are left alone.
 */
@SuppressWarnings({"unused", "deprecation"})
public final class CustomFont {
    /** The id the row is registered under. */
    public static final String ID = "fakh_custom_font";

    private static final String NAME_KEY = "fakh_custom_font_name";
    private static final String FILE = "fakh_custom_font";
    private static final SparseArray<Typeface> CACHE = new SparseArray<>();
    private static Typeface base;
    private static boolean loaded;
    private static WeakReference<TextView> title = new WeakReference<>(null);

    private CustomFont() {
    }

    /**
     * Injected at the start of the app's ResourcesCompat.loadFont. Returns the picked font in the weight and slant of
     * the font resource, or null to let the app load the resource itself.
     *
     * @param context the context the font is loaded for
     * @param value   the resolved font resource, whose string is its file path
     * @param style   the text style the resource is loaded for
     * @return the typeface that takes the place of the font, or null
     */
    public static synchronized Typeface override(Context context, TypedValue value, int style) {
        try {
            if (value == null || value.string == null) return null;
            String path = value.string.toString();
            String name = path.substring(path.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
            if (!name.startsWith("proximanova") && !name.contains("copernicus")) return null;
            if (!loaded) {
                loaded = true;
                File file = new File(context.getFilesDir(), FILE);
                base = file.exists() ? new Typeface.Builder(file).build() : null;
            }
            if (base == null) return null;
            // A family file lists its fonts, so the text style says which one is wanted.
            boolean family = name.endsWith(".xml");
            boolean italic = family ? (style & Typeface.ITALIC) != 0 : name.contains("italic");
            int weight = family ? ((style & Typeface.BOLD) != 0 ? 700 : 400) : weight(name);
            int key = weight * 2 + (italic ? 1 : 0);
            Typeface typeface = CACHE.get(key);
            if (typeface == null) {
                typeface = Typeface.create(base, weight, italic);
                CACHE.put(key, typeface);
            }
            return typeface;
        } catch (RuntimeException failure) {
            return null;
        }
    }

    private static int weight(String name) {
        if (name.contains("heavy") || name.contains("extrabold")) return 800;
        if (name.contains("semibold")) return 600;
        if (name.contains("bold")) return 700;
        if (name.contains("medium")) return 500;
        if (name.contains("light")) return 300;
        return 400;
    }

    /**
     * Wires the Custom font row of the Settings screen: its title with the picked file under it, and what a tap does.
     * A row of a patch that is not in the app stays hidden.
     *
     * @param root the view of the Settings screen
     */
    public static void row(View root) {
        try {
            View row = root.findViewWithTag(ID);
            if (row == null || !Features.has(ID)) return;
            row.setVisibility(View.VISIBLE);
            ((TextView) ((ViewGroup) row).getChildAt(0)).setText(I18n.tr("Custom font"));
            TextView value = (TextView) ((ViewGroup) row).getChildAt(1);
            title = new WeakReference<>(value);
            show(value);
            row.setOnClickListener(view -> {
                Activity activity = activity(view.getContext());
                if (activity == null) return;
                if (Features.text(NAME_KEY, "").isEmpty()) {
                    pick(activity);
                    return;
                }
                new AlertDialog.Builder(activity)
                        .setTitle(I18n.tr("Custom font"))
                        .setItems(new String[]{I18n.tr("Choose font file"), I18n.tr("Use the app's font")}, (dialog, which) -> {
                            if (which == 0) {
                                pick(activity);
                                return;
                            }
                            new File(activity.getFilesDir(), FILE).delete();
                            Features.setText(NAME_KEY, "");
                            show(title.get());
                            RestartBar.show(activity, 0, false);
                        })
                        .show();
            });
        } catch (RuntimeException ignored) {
            // The screen keeps its own rows.
        }
    }

    /** Writes the picked file under the title. */
    private static void show(TextView value) {
        if (value == null) return;
        String name = Features.text(NAME_KEY, "");
        value.setText(name.isEmpty() ? I18n.tr("The app's font") : name);
    }

    private static void pick(Activity activity) {
        activity.getFragmentManager().beginTransaction().add(new Picker(), "fakh_font").commitAllowingStateLoss();
    }

    private static Activity activity(Context context) {
        while (context instanceof ContextWrapper) {
            if (context instanceof Activity) return (Activity) context;
            context = ((ContextWrapper) context).getBaseContext();
        }
        return null;
    }

    /**
     * Starts the system file picker and keeps the font it returns, then removes itself. Public with a public
     * constructor, so the system can restore it if the app is recreated while the picker is open.
     */
    public static final class Picker extends Fragment {
        private static final int REQUEST = 7104;

        @Override
        public void onCreate(Bundle state) {
            super.onCreate(state);
            if (state != null) return;
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
                    .addCategory(Intent.CATEGORY_OPENABLE), REQUEST);
        }

        @Override
        public void onActivityResult(int request, int result, Intent data) {
            Activity activity = getActivity();
            getFragmentManager().beginTransaction().remove(this).commitAllowingStateLoss();
            Uri uri = data == null ? null : data.getData();
            if (request != REQUEST || result != Activity.RESULT_OK || uri == null || activity == null) return;
            File target = new File(activity.getFilesDir(), FILE);
            File temp = new File(activity.getFilesDir(), FILE + ".tmp");
            try (InputStream in = activity.getContentResolver().openInputStream(uri)) {
                Files.copy(in, temp.toPath(), StandardCopyOption.REPLACE_EXISTING);
                if (new Typeface.Builder(temp).build() == null) throw new IllegalArgumentException("Not a font");
                Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception failure) {
                temp.delete();
                Toast.makeText(activity, I18n.tr("This file is not a font"), Toast.LENGTH_SHORT).show();
                return;
            }
            Features.setText(NAME_KEY, name(activity, uri));
            show(title.get());
            RestartBar.show(activity, 0, false);
        }

        /** The file name the picker shows for the font, or a fallback when the provider gives none. */
        private static String name(Context context, Uri uri) {
            try (Cursor cursor = context.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                if (cursor != null && cursor.moveToFirst() && cursor.getString(0) != null) return cursor.getString(0);
            } catch (RuntimeException ignored) {
                // The font is kept under a generic name.
            }
            return I18n.tr("Custom font");
        }
    }
}
