/*
 * Copyright 2026 amfakh
 * SPDX-License-Identifier: GPL-3.0-only
 */

package app.fakh.extension.moovit;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.text.method.PasswordTransformationMethod;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.security.MessageDigest;

import app.fakh.extension.shared.Features;
import app.fakh.extension.shared.HostedScreens;
import app.fakh.extension.shared.I18n;
import app.fakh.extension.shared.MaterialYou;
import app.fakh.extension.shared.RestartBar;

/**
 * The Fakh Patches page, opened from the row in Moovit's side menu, in the look of Moovit's Settings screen. It picks the
 * map and takes the Google Maps API key, with a guide to getting one.
 */
public final class FakhPatchesActivity extends Activity {
    /** The intent extra that opens the guide to an API key in place of the settings. */
    private static final String GUIDE = "guide";

    private RadioButton osm;
    private RadioButton google;
    private View setup;
    private LinearLayout photon;
    private EditText key;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // On mount installs a stock activity hosts this screen, with its own theme.
        setTheme(getResources().getIdentifier("MoovitTheme", "style", getPackageName()));
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window window = getWindow();
        window.setStatusBarColor(color("colorSurface"));
        window.getDecorView().setSystemUiVisibility(MaterialYou.night(this)
                ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        boolean guide = getIntent().getBooleanExtra(GUIDE, false);
        LinearLayout content = column();
        content.setBackgroundColor(color("android:colorBackground"));
        content.setPadding(dp(16), dp(16), dp(16), dp(24));
        if (guide) addGuide(content);
        else addSettings(content);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(content);
        LinearLayout page = column();
        page.setBackgroundColor(color("android:colorBackground"));
        View header = header(guide ? "Get an API key" : "Fakh Patches");
        page.addView(header);
        // The header reaches under the status bar; the bottom inset also holds the keyboard.
        page.setOnApplyWindowInsetsListener((view, insets) -> {
            header.setPadding(0, insets.getSystemWindowInsetTop(), 0, 0);
            view.setPadding(0, 0, 0, insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        page.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(page);
    }

    private void addSettings(LinearLayout content) {
        content.addView(text(I18n.tr("Map"), 14, true));
        osm = option(content, "OpenStreetMap", "Works without setup. Street View opens in Google Maps or the browser, and search has no place suggestions from Google.");
        google = option(content, "Google Maps", "Needs your own API key. Brings back traffic and Street View inside Moovit.");
        setup = setup();
        content.addView(setup);
        photon = column();
        toggle(photon, "OpenStreetMap place suggestions", MapSettings.PHOTON,
                "Shows places from OpenStreetMap contributors in search. Sends what you type and your approximate location to photon.komoot.io.");
        content.addView(photon);
        osm.setOnClickListener(view -> pick(false));
        google.setOnClickListener(view -> pick(true));
        check(Features.value(MapSettings.GOOGLE, false));
    }

    /** How to make a key in Google Cloud. In English only, like the names of the buttons it sends the user to. */
    private void addGuide(LinearLayout content) {
        content.addView(text("You do this in Google Cloud, in a browser. Google asks for a payment card, but personal use normally stays "
                + "within its free monthly quota.", 14, true));
        step(content, "1. Create a project", "Sign in to Google Cloud and create a project with any name.");
        link(content, "Create a project", "projectcreate");
        step(content, "2. Turn on billing", "Add a billing account and link it to the project. The map does not load without one.");
        link(content, "Open Billing", "billing");
        step(content, "3. Turn on the APIs", "Tap Enable on each page. Places API (New) is only for Google place suggestions in search.");
        link(content, "Maps SDK for Android", "apis/library/maps-android-backend.googleapis.com");
        link(content, "Places API (New)", "apis/library/places.googleapis.com");
        step(content, "4. Create the key", "Tap Create credentials, then API key.");
        link(content, "Open Credentials", "apis/credentials");
        step(content, "5. Restrict the key", "Under Application restrictions, pick Android apps and add this package and SHA-1. Tap one to copy it.");
        content.addView(copyable(getPackageName()));
        content.addView(copyable(sha1()));
        content.addView(text("Under API restrictions, select only the APIs from step 3, then save.", 14, true));
        step(content, "6. Set daily limits", "These keep you within the free quota, so you are not charged. Set AutocompletePlacesRequest per day "
                + "to 300 and Street View Requests per day to 100. Map loads are free.");
        link(content, "Places API (New) quotas", "apis/api/places.googleapis.com/quotas");
        link(content, "Maps SDK for Android quotas", "apis/api/maps-android-backend.googleapis.com/quotas");
        step(content, "7. Add the key to Moovit", "Copy the key, go back to Fakh Patches, paste it, tap Save and restart Moovit. "
                + "Changes in Google Cloud can take up to 5 minutes to work.");
    }

    private void step(LinearLayout content, String title, String about) {
        TextView name = text(title, 18, false);
        name.setPadding(0, dp(24), 0, dp(4));
        content.addView(name);
        content.addView(text(about, 14, true));
    }

    /** A line that opens a page of the Google Cloud console. */
    private void link(LinearLayout content, String label, String path) {
        content.addView(action(label, view -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://console.cloud.google.com/" + path)));
            } catch (ActivityNotFoundException e) {
                Log.w("FakhMaps", "No browser to open Google Cloud", e);
            }
        }));
    }

    /** A line in the accent color that does something when tapped. */
    private TextView action(String label, View.OnClickListener tapped) {
        TextView view = text(label, 16, false);
        view.setTextColor(color("android:colorControlActivated"));
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setMinHeight(dp(48));
        view.setBackgroundResource(attribute("android:selectableItemBackground").resourceId);
        view.setOnClickListener(tapped);
        return view;
    }

    private View header(String name) {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(color("colorSurface"));
        ImageView back = new ImageView(this);
        back.setImageResource(attribute("android:homeAsUpIndicator").resourceId);
        back.setColorFilter(color("colorOnSurface"));
        back.setScaleType(ImageView.ScaleType.CENTER);
        back.setContentDescription(I18n.tr("Back"));
        back.setBackgroundResource(attribute("android:selectableItemBackgroundBorderless").resourceId);
        back.setOnClickListener(view -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(dp(56), dp(56)));
        TextView title = text(name, 20, false);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(dp(16), 0, 0, 0);
        bar.addView(title);
        return bar;
    }

    /** Adds a map to pick, with a line about it under its name. */
    private RadioButton option(LinearLayout content, String name, String about) {
        RadioButton button = new RadioButton(this);
        button.setText(name);
        button.setTextSize(18);
        button.setTextColor(color("colorOnSurface"));
        button.setPadding(dp(12), 0, 0, 0);
        button.setMinHeight(dp(48));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(8);
        content.addView(button, params);
        TextView line = text(I18n.tr(about), 14, true);
        line.setPadding(dp(44), 0, 0, 0);
        line.setOnClickListener(view -> button.performClick());
        content.addView(line);
        return button;
    }

    /** The key's field, its Save button, the link to the guide, and the switch for place suggestions. */
    private View setup() {
        LinearLayout box = column();
        box.setPadding(0, dp(24), 0, 0);
        key = new EditText(this);
        key.setHint(I18n.tr("Google Maps API key"));
        key.setSingleLine(true);
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setText(Features.text(MapSettings.KEY, ""));
        CheckBox eye = new CheckBox(this);
        eye.setButtonDrawable(null);
        eye.setForeground(getDrawable(getResources().getIdentifier("design_password_eye", "drawable", getPackageName())));
        eye.setForegroundGravity(Gravity.CENTER);
        eye.setForegroundTintList(ColorStateList.valueOf(color("colorOnSurface")));
        eye.setContentDescription(I18n.tr("Show API key"));
        eye.setOnCheckedChangeListener((view, shown) -> {
            key.setTransformationMethod(shown ? null : PasswordTransformationMethod.getInstance());
            key.setSelection(key.length());
        });
        LinearLayout field = new LinearLayout(this);
        field.setGravity(Gravity.CENTER_VERTICAL);
        field.addView(key, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        field.addView(eye, new LinearLayout.LayoutParams(dp(48), dp(48)));
        box.addView(field);
        Button save = new Button(this);
        save.setText(I18n.tr("Save"));
        save.setTextColor(Color.WHITE);
        save.setBackgroundTintList(ColorStateList.valueOf(color("android:colorControlActivated")));
        save.setOnClickListener(view -> saveKey());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(8), 0, dp(8));
        box.addView(save, params);
        LinearLayout.LayoutParams wide = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wide.bottomMargin = dp(8);
        box.addView(action(I18n.tr("How to get and restrict an API key"), view ->
                startActivity(HostedScreens.intent(this, FakhPatchesActivity.class).putExtra(GUIDE, true))), wide);
        toggle(box, "Google place suggestions", MapSettings.PLACES,
                "Shows places from Google in search. Turn on Places API (New) in Google Cloud and allow it for the key.");
        return box;
    }

    /** Adds a switch saved under {@code id}, with a line about it under its name. */
    private void toggle(LinearLayout box, String name, String id, String about) {
        Switch toggle = new Switch(this);
        toggle.setText(I18n.tr(name));
        toggle.setTextSize(18);
        toggle.setTextColor(color("colorOnSurface"));
        toggle.setMinHeight(dp(48));
        toggle.setChecked(Features.value(id, false));
        toggle.setOnCheckedChangeListener((view, on) -> {
            Features.set(id, on);
            RestartBar.show(this, 0);
        });
        LinearLayout.LayoutParams below = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        below.topMargin = dp(16);
        box.addView(toggle, below);
        box.addView(text(I18n.tr(about), 14, true));
    }

    private void check(boolean own) {
        osm.setChecked(!own);
        google.setChecked(own);
        setup.setVisibility(own ? View.VISIBLE : View.GONE);
        photon.setVisibility(own ? View.GONE : View.VISIBLE);
    }

    /** Google Maps is saved only once there is a key for it. */
    private void pick(boolean own) {
        check(own);
        if (!own || !Features.text(MapSettings.KEY, "").isEmpty()) save(own);
    }

    private void saveKey() {
        String typed = key.getText().toString().trim();
        if (!typed.matches("AIza[\\w-]{35}")) {
            key.setError(I18n.tr("This is not a Google API key. It starts with AIza and has 39 characters."));
            key.requestFocus();
            return;
        }
        Features.setText(MapSettings.KEY, typed);
        save(true);
    }

    private void save(boolean own) {
        Features.set(MapSettings.GOOGLE, own);
        RestartBar.show(this, 0);
    }

    /** A line that copies itself when tapped. */
    private TextView copyable(String content) {
        TextView view = text(content, 14, false);
        view.setTypeface(Typeface.MONOSPACE);
        view.setPadding(0, dp(12), 0, dp(12));
        view.setBackgroundResource(attribute("android:selectableItemBackground").resourceId);
        view.setOnClickListener(v -> getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(null, content)));
        return view;
    }

    /** The SHA-1 of the certificate this APK is signed with, as Google Cloud takes it. */
    @SuppressWarnings("deprecation")
    private String sha1() {
        try {
            Signature[] signers = Build.VERSION.SDK_INT >= 28
                ? getPackageManager().getPackageInfo(getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES).signingInfo.getApkContentsSigners()
                : getPackageManager().getPackageInfo(getPackageName(), PackageManager.GET_SIGNATURES).signatures;
            StringBuilder hex = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-1").digest(signers[0].toByteArray())) {
                hex.append(hex.length() == 0 ? "" : ":").append(String.format("%02X", b));
            }
            return hex.toString();
        } catch (Exception e) {
            Log.w("FakhMaps", "Could not read the signing certificate", e);
            return "";
        }
    }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private TextView text(String content, int size, boolean secondary) {
        TextView view = new TextView(this);
        view.setText(content);
        view.setTextSize(size);
        view.setTextColor(color("colorOnSurface"));
        if (secondary) view.setAlpha(0.7f);
        return view;
    }

    /** A color of Moovit's theme, which has a light and a dark version. */
    private int color(String name) {
        TypedValue value = attribute(name);
        return value.resourceId != 0 ? getColor(value.resourceId) : value.data;
    }

    private TypedValue attribute(String name) {
        TypedValue value = new TypedValue();
        int id = name.startsWith("android:")
                ? getResources().getIdentifier(name.substring(8), "attr", "android")
                : getResources().getIdentifier(name, "attr", getPackageName());
        getTheme().resolveAttribute(id, value, true);
        return value;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
