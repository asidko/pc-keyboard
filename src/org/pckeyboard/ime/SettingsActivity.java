// PC Keyboard. GPL v3, see LICENSE.
package org.pckeyboard.ime;

import android.app.Activity;
import android.app.Fragment;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.preference.ListPreference;
import android.preference.Preference;
import android.preference.PreferenceCategory;
import android.preference.PreferenceFragment;
import android.preference.PreferenceGroup;
import android.preference.PreferenceScreen;
import android.preference.SwitchPreference;
import android.provider.Settings;
import android.text.InputType;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The settings: a list of pages like that of Gboard, with a field below to try each change at once.
 * Android's own preferences are deprecated in favour of a library, but this app has none.
 */
@SuppressWarnings("deprecation")
public final class SettingsActivity extends Activity {
    private static final String PAGE = "page";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        int gap = Math.round(12 * getResources().getDisplayMetrics().density);
        LinearLayout all = new LinearLayout(this);
        all.setOrientation(LinearLayout.VERTICAL);
        FrameLayout page = new FrameLayout(this);
        page.setId(R.id.page);
        all.addView(page, new LinearLayout.LayoutParams(-1, 0, 1));
        EditText field = new EditText(this);
        field.setHint(R.string.try_it);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setSaveEnabled(false);
        field.setMaxLines(3);
        LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(-1, -2);
        at.setMargins(gap, 0, gap, gap / 2);
        all.addView(field, at);
        setContentView(all);
        page.setFocusableInTouchMode(true);
        page.requestFocus();  // not the field, whose keyboard would cover the list
        getFragmentManager().addOnBackStackChangedListener(this::title);
        if (state == null) getFragmentManager().beginTransaction().replace(R.id.page, new Page()).commit();
        title();
    }

    private void title() {
        int depth = getFragmentManager().getBackStackEntryCount();
        if (getActionBar() == null) return;
        getActionBar().setDisplayHomeAsUpEnabled(depth > 0);
        setTitle(depth == 0 ? getString(R.string.app_name)
            : getFragmentManager().getBackStackEntryAt(depth - 1).getBreadCrumbTitle());
    }

    @Override public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() != android.R.id.home) return super.onOptionsItemSelected(item);
        getFragmentManager().popBackStack();
        return true;
    }

    // Also when Android's list of keyboards closes.
    @Override public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        Fragment page = getFragmentManager().findFragmentById(R.id.page);
        if (has && page instanceof Page) ((Page) page).refreshSetup();
    }

    void open(int page) {
        Fragment next = new Page();
        Bundle which = new Bundle();
        which.putInt(PAGE, page);
        next.setArguments(which);
        getFragmentManager().beginTransaction().setTransition(android.app.FragmentTransaction.TRANSIT_FRAGMENT_OPEN)
            .replace(R.id.page, next).setBreadCrumbTitle(page).addToBackStack(null).commit();
    }

    public static final class Page extends PreferenceFragment {
        private PreferenceGroup setup;

        @Override public void onCreate(Bundle state) {
            super.onCreate(state);
            getPreferenceManager().setSharedPreferencesName(KeyboardService.SETTINGS);
            PreferenceScreen list = getPreferenceManager().createPreferenceScreen(getContext());
            setPreferenceScreen(list);
            int page = getArguments() == null ? 0 : getArguments().getInt(PAGE);
            if (page == R.string.languages) languages(list);
            else if (page == R.string.preferences) preferences(list);
            else if (page == R.string.gestures) gestures(list);
            else if (page == R.string.about) about(list);
            else main(list);
        }

        private void main(PreferenceScreen list) {
            setup = category(list, R.string.setup);
            action(setup, R.string.enable, getString(R.string.enable_more), R.drawable.ic_keys,
                () -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
            action(setup, R.string.choose, getString(R.string.choose_more), R.drawable.ic_keys,
                () -> getContext().getSystemService(InputMethodManager.class).showInputMethodPicker());
            page(list, R.string.languages, languageNames(), R.drawable.ic_globe);
            page(list, R.string.preferences, getString(R.string.preferences_more), R.drawable.ic_sliders);
            choice(list, KeyboardService.THEME, R.string.theme, "0", new String[] {"0", "1", "2"}, new String[] {
                getString(R.string.theme_system), getString(R.string.theme_light), getString(R.string.theme_dark)})
                .setIcon(R.drawable.ic_palette);
            page(list, R.string.gestures, getString(R.string.gestures_more), R.drawable.ic_hand);
            text(list, R.string.privacy, getString(R.string.private_note)).setIcon(R.drawable.ic_shield);
            page(list, R.string.about, getString(R.string.about_more), R.drawable.ic_info);
        }

        @Override public void onResume() {
            super.onResume();
            refreshSetup();
        }

        /** The first two lines are there only as long as they are needed. */
        void refreshSetup() {
            if (setup == null) return;
            String own = getContext().getPackageName();
            boolean enabled = false;
            for (InputMethodInfo one : getContext().getSystemService(InputMethodManager.class).getEnabledInputMethodList())
                enabled |= one.getPackageName().equals(own);
            String current = Settings.Secure.getString(getContext().getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            boolean chosen = enabled && current != null && current.startsWith(own + "/");
            setup.getPreference(0).setEnabled(!enabled);
            setup.getPreference(1).setEnabled(enabled && !chosen);
            if (chosen) getPreferenceScreen().removePreference(setup);
            else getPreferenceScreen().addPreference(setup);
            Preference languages = findPreference(getString(R.string.languages));
            if (languages != null) languages.setSummary(languageNames());
        }

        // ---- Languages ----

        private static final String[] CODES = {"en", "ru", "uk"}, NAMES = {"English (US)", "Русский", "Українська"};

        private List<String> on() {
            List<String> on = new ArrayList<>(Arrays.asList(
                getPreferenceManager().getSharedPreferences().getString("languages", "en,ru,uk").split(",")));
            on.retainAll(Arrays.asList(CODES));
            if (on.isEmpty()) on.add(CODES[0]);
            return on;
        }

        private String languageNames() {
            List<String> on = on(), names = new ArrayList<>();
            for (int i = 0; i < CODES.length; i++) if (on.contains(CODES[i])) names.add(NAMES[i]);
            return String.join(", ", names);
        }

        private void languages(PreferenceScreen list) {
            for (int i = 0; i < CODES.length; i++) {
                String code = CODES[i];
                SwitchPreference one = new SwitchPreference(getContext());
                one.setPersistent(false);
                one.setTitle(NAMES[i]);
                list.addPreference(one);
                one.setChecked(on().contains(code));
                one.setOnPreferenceChangeListener((p, value) -> {
                    List<String> now = on(), sorted = new ArrayList<>();
                    now.remove(code);
                    if ((Boolean) value) now.add(code);
                    if (now.isEmpty()) {
                        Toast.makeText(getContext(), R.string.languages_one, Toast.LENGTH_SHORT).show();
                        return false;
                    }
                    for (String c : CODES) if (now.contains(c)) sorted.add(c);
                    save("languages", String.join(",", sorted));
                    return true;
                });
            }
            note(list, R.string.languages_help);
        }

        // ---- Preferences ----

        private void preferences(PreferenceScreen list) {
            PreferenceGroup layout = category(list, R.string.layout);
            toggle(layout, "numbers", R.string.numbers, true);
            choice(layout, "controls", R.string.controls, "block", new String[] {"block", "line"},
                new String[] {getString(R.string.controls_block), getString(R.string.controls_line)});
            slider(layout, "gap", R.string.gap, getString(R.string.gap_help), 2, 12, 1, 2);
            slider(layout, "portrait.rows", R.string.rows_portrait, null, 118, 222, 4, 158);
            slider(layout, "landscape.rows", R.string.rows_landscape, null, 118, 222, 4, 158);
            toggle(layout, "portrait.floating", R.string.float_portrait, false);
            toggle(layout, "landscape.floating", R.string.float_landscape, true);
            PreferenceGroup press = category(list, R.string.key_press);
            toggle(press, "terminal_kb_haptic", R.string.haptic, true);
            toggle(press, "terminal_kb_flick", R.string.flick, true);
            choice(press, "terminal_kb_lp_delay", R.string.delay, "350", new String[] {"250", "350", "500"},
                new String[] {"250 ms", "350 ms", "500 ms"});
        }

        private void gestures(PreferenceScreen list) {
            choice(list, "terminal_kb_scrub_gain", R.string.scrub, "3", new String[] {"1", "2", "3", "4", "5"},
                new String[] {"1×", "2×", "3×", "4×", "5×"});
            choice(list, "terminal_kb_slop_gain", R.string.slop, "1", new String[] {"0.7", "1", "1.5"},
                new String[] {"Near", "Normal", "Far"});
            text(list, R.string.gesture_up, getString(R.string.gesture_up_more));
            text(list, R.string.gesture_down, getString(R.string.gesture_down_more));
            text(list, R.string.gesture_side, getString(R.string.gesture_side_more));
            text(list, R.string.gesture_hold, getString(R.string.gesture_hold_more));
        }

        private void about(PreferenceScreen list) {
            String version = "";
            try {
                version = getContext().getPackageManager().getPackageInfo(getContext().getPackageName(), 0).versionName;
            } catch (android.content.pm.PackageManager.NameNotFoundException ignored) { }
            text(list, R.string.version, version);
            text(list, R.string.how, getString(R.string.help));
            action(list, R.string.based_on, getString(R.string.credit), 0,
                () -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(KeyboardService.SOURCE))));
        }

        // ---- Lines of the list ----

        private void save(String key, String value) {
            getPreferenceManager().getSharedPreferences().edit().putString(key, value).apply();
            KeyboardService.settingsChanged();
        }

        private PreferenceGroup category(PreferenceGroup in, int title) {
            PreferenceCategory c = new PreferenceCategory(getContext());
            c.setTitle(title);
            c.setOrder(in == getPreferenceScreen() && title == R.string.setup ? -1 : in.getPreferenceCount());
            in.addPreference(c);
            return c;
        }

        private Preference text(PreferenceGroup in, int title, String more) {
            Preference p = new Preference(getContext());
            p.setPersistent(false);
            p.setTitle(title);
            p.setSummary(more);
            p.setSelectable(false);
            in.addPreference(p);
            return p;
        }

        private void note(PreferenceGroup in, int what) {
            Preference p = text(in, what, null);
            p.setTitle(null);
            p.setSummary(what);
        }

        private Preference action(PreferenceGroup in, int title, String more, int icon, Runnable run) {
            Preference p = text(in, title, more);
            p.setSelectable(true);
            if (icon != 0) p.setIcon(icon);
            p.setOnPreferenceClickListener(x -> {
                run.run();
                return true;
            });
            return p;
        }

        private void page(PreferenceGroup in, int title, String more, int icon) {
            action(in, title, more, icon, () -> ((SettingsActivity) getActivity()).open(title)).setKey(getString(title));
        }

        private Preference choice(PreferenceGroup in, String key, int title, String usual, String[] values, String[] names) {
            ListPreference p = new ListPreference(getContext());
            p.setPersistent(false);
            p.setTitle(title);
            p.setDialogTitle(title);
            p.setEntries(names);
            p.setEntryValues(values);
            p.setSummary("%s");
            in.addPreference(p);
            String now = getPreferenceManager().getSharedPreferences().getString(key, usual);
            p.setValue(Arrays.asList(values).contains(now) ? now : usual);
            p.setOnPreferenceChangeListener((x, value) -> {
                save(key, (String) value);
                return true;
            });
            return p;
        }

        private void toggle(PreferenceGroup in, String key, int title, boolean usual) {
            SwitchPreference p = new SwitchPreference(getContext());
            p.setPersistent(false);
            p.setTitle(title);
            in.addPreference(p);
            p.setChecked(getPreferenceManager().getSharedPreferences().getString(key, usual ? "1" : "0").equals("1"));
            p.setOnPreferenceChangeListener((x, value) -> {
                save(key, (Boolean) value ? "1" : "0");
                return true;
            });
        }

        private void slider(PreferenceGroup in, String key, int title, String more, int min, int max, int step, int usual) {
            int now = usual;
            try {
                now = Integer.parseInt(getPreferenceManager().getSharedPreferences().getString(key, String.valueOf(usual)));
            } catch (NumberFormatException ignored) { }
            in.addPreference(new Slider(getContext(), title, more, min, max, step, now, value -> save(key, String.valueOf(value))));
        }
    }
}
