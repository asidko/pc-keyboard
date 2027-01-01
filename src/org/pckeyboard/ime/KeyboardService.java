// PC Keyboard. GPL v3, see LICENSE. The object Phone follows SoftKeys.java of PocketNT.
package org.pckeyboard.ime;

import android.Manifest;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.RectF;
import android.graphics.Region;
import android.inputmethodservice.InputMethodService;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.webkit.JavascriptInterface;
import android.webkit.JsResult;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Shows the page as a keyboard. Its view is as large as the screen and transparent, as in PocketNT; Android learns
 * from the page where the keys are, and gives every other touch to the app below. What is typed is never stored or logged.
 */
public final class KeyboardService extends InputMethodService {
    static final String SOURCE = "https://github.com/everettjf/PocketNT";
    /** The settings, all of them strings, under the names that the page gives them. */
    static final String SETTINGS = "settings";
    static final String THEME = "theme";
    private static final int LONGEST = 100000, CLIPS = 30;

    /** What was copied, the newest first: [text, time]. Only in memory. */
    private static final List<Object[]> clips = new ArrayList<>();
    private static long clipSeen;

    private static KeyboardService running;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ClipboardManager.OnPrimaryClipChangedListener changed = () -> {
        noteClip();
        run("window.refreshClipboard?.()");
    };
    private final RectF keys = new RectF();  // in parts of the view's size
    private float docked;                    // height of the docked keys, also as a part; 0 if they float
    private volatile boolean secret;
    private SharedPreferences prefs;
    private ClipboardManager clipboard;
    private FrameLayout root;
    private WebView web;
    private AlertDialog dialog;
    private Voice voice;
    private String field = "";

    @Override public void onCreate() {
        super.onCreate();
        prefs = getSharedPreferences(SETTINGS, Context.MODE_PRIVATE);
        running = this;
        clipboard = getSystemService(ClipboardManager.class);
        // All the time, not only while the keys are shown: most things are copied without them.
        clipboard.addPrimaryClipChangedListener(changed);
        voice = new Voice(this, new Voice.Keyboard() {
            @Override public void show(JSONObject state) { run("window.voice?.(" + state + ")"); }
            @Override public void write(String text) { KeyboardService.this.write(text); }
            @Override public char before() {
                InputConnection to = getCurrentInputConnection();
                CharSequence text = to == null ? null : to.getTextBeforeCursor(1, 0);
                return text == null || text.length() == 0 ? 0 : text.charAt(text.length() - 1);
            }
        });
    }

    /** Android's question was answered with yes. */
    static void microphoneAllowed() {
        if (running != null) running.voice.fetch();
    }

    /** Empty if there is no text or too much of it. */
    private static String textOf(ClipData data) {
        CharSequence text = data == null || data.getItemCount() == 0 ? null : data.getItemAt(0).getText();
        return text == null || text.length() > LONGEST ? "" : text.toString();
    }

    private void noteClip() {
        ClipData data = clipboard.getPrimaryClip();
        if (data == null) return;
        ClipDescription about = data.getDescription();
        synchronized (clips) {
            if (about.getTimestamp() == clipSeen) return;
            clipSeen = about.getTimestamp();
            // Password managers mark what they copy. The name is ClipDescription.EXTRA_IS_SENSITIVE, from Android 13 on.
            if (about.getExtras() != null && about.getExtras().getBoolean("android.content.extra.IS_SENSITIVE")) return;
            String text = textOf(data);
            if (text.trim().isEmpty()) return;
            clips.removeIf(clip -> clip[0].equals(text));
            clips.add(0, new Object[] {text, System.currentTimeMillis()});
            if (clips.size() > CLIPS) clips.remove(CLIPS);
        }
    }

    /** The settings pages have changed something. On the main thread. */
    static void settingsChanged() {
        if (running == null) return;
        running.run("window.reloadSettings?.()");
        if (running.web != null) running.strip();
    }

    @Override public View onCreateInputView() {
        // Android asks again after each change of the configuration. The page can stay, it arranges itself.
        if (root == null) root = new FrameLayout(this) {
            @Override protected void onMeasure(int width, int height) {
                int all = MeasureSpec.getMode(height) == MeasureSpec.UNSPECIFIED
                    ? getResources().getDisplayMetrics().heightPixels : MeasureSpec.getSize(height);
                super.onMeasure(width, MeasureSpec.makeMeasureSpec(all, MeasureSpec.EXACTLY));
            }
        };
        else if (root.getParent() != null) ((ViewGroup) root.getParent()).removeView(root);
        if (web == null) load();
        return root;
    }

    private void load() {
        String page;
        try (InputStream in = getResources().openRawResource(R.raw.omta)) {
            // InputStream.readAllBytes is only there from Android 13 on.
            ByteArrayOutputStream all = new ByteArrayOutputStream(1 << 18);
            byte[] part = new byte[1 << 16];
            for (int n; (n = in.read(part)) >= 0; ) all.write(part, 0, n);
            page = all.toString("UTF-8");
        } catch (IOException error) {
            throw new IllegalStateException(error);
        }
        web = new WebView(this);
        WebSettings settings = web.getSettings();
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setBlockNetworkLoads(true);
        settings.setJavaScriptEnabled(true);
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onJsConfirm(WebView view, String url, String message, JsResult result) {
                show(builder().setMessage(message).setPositiveButton(R.string.yes, (d, w) -> result.confirm())
                    .setNegativeButton(R.string.no, null).setOnDismissListener(d -> result.cancel()));
                return true;
            }
        });
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return true;
            }

            @Override public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
                if (view == web) {
                    dispose();
                    if (isInputViewShown()) load();
                }
                return true;
            }
        });
        web.setBackgroundColor(Color.TRANSPARENT);
        web.setVerticalScrollBarEnabled(false);
        web.setHorizontalScrollBarEnabled(false);
        web.addJavascriptInterface(new Phone(), "Phone");
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
        web.loadDataWithBaseURL("https://keyboard.invalid/", page, "text/html", "UTF-8", null);
    }

    private void dispose() {
        if (web == null) return;
        root.removeView(web);
        web.destroy();
        web = null;
        keys.setEmpty();
        docked = 0;
    }

    @Override public void onDestroy() {
        running = null;
        voice.cancel();
        clipboard.removePrimaryClipChangedListener(changed);
        if (dialog != null) dialog.dismiss();
        dispose();
        super.onDestroy();
    }

    // In landscape Android would otherwise cover the app with a text field of its own.
    @Override public boolean onEvaluateFullscreenMode() {
        return false;
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        secret = isPassword(info.inputType);
        String now = info.packageName + " " + info.fieldId;
        if (secret || !now.equals(field)) voice.leave();  // what was said belongs to the field before
        field = now;
    }

    @Override public void onWindowShown() {
        super.onWindowShown();
        if (web == null && root != null) load();
        run("window.refreshKeyboardTheme?.();window.refreshKeys?.()");
        strip();
    }

    @Override public void onWindowHidden() {
        voice.leave();
        if (dialog != null) dialog.dismiss();
        run("window.resetKeys?.()");
        super.onWindowHidden();
    }

    @Override public void onConfigurationChanged(Configuration now) {
        super.onConfigurationChanged(now);
        run("window.refreshKeyboardTheme?.()");
        strip();
    }

    private void run(String script) {
        if (web != null) web.evaluateJavascript(script, null);
    }

    private static boolean isPassword(int type) {
        int kind = type & InputType.TYPE_MASK_CLASS, variation = type & InputType.TYPE_MASK_VARIATION;
        return kind == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            || kind == InputType.TYPE_CLASS_TEXT && (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD
                || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
                || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
    }

    // 0 follows Android, 1 is light, 2 is dark.
    private int theme() {
        String mode = prefs.getString(THEME, "0");
        return mode.equals("1") ? 1 : mode.equals("2") ? 2 : 0;
    }

    private boolean light() {
        int mode = theme();
        if (mode != 0) return mode == 1;
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_YES;
    }

    /** The place of Android's gestures below docked keys gets their colour. */
    private void strip() {
        Window window = getWindow().getWindow();
        boolean light = light();
        window.setNavigationBarContrastEnforced(false);
        window.setNavigationBarColor(docked == 0 ? Color.TRANSPARENT : light ? 0xFFE3EAF1 : 0xFF0A0D12);
        int flag = android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        if (window.getInsetsController() != null)
            window.getInsetsController().setSystemBarsAppearance(light && docked != 0 ? flag : 0, flag);
    }

    @Override public void onComputeInsets(Insets out) {
        super.onComputeInsets(out);
        if (root == null || web == null) return;
        int[] at = new int[2];
        web.getLocationInWindow(at);
        int width = web.getWidth(), height = web.getHeight();
        // Floating keys lie over the app; docked ones move it up.
        int top = docked > 0 ? at[1] + Math.round((1 - docked) * height) : getWindow().getWindow().getDecorView().getHeight();
        out.contentTopInsets = out.visibleTopInsets = top;
        out.touchableInsets = Insets.TOUCHABLE_INSETS_REGION;
        out.touchableRegion.set(at[0] + (int) (keys.left * width), at[1] + (int) (keys.top * height),
            at[0] + (int) Math.ceil(keys.right * width), at[1] + (int) Math.ceil(keys.bottom * height));
    }

    // ---- Keys ----

    /** More than once only for the arrows of a swipe. */
    private void press(int vk, int mask, int times) {
        InputConnection to = getCurrentInputConnection();
        EditorInfo field = getCurrentInputEditorInfo();
        if (to == null || field == null) return;
        boolean plain = field.inputType != InputType.TYPE_NULL;
        char c = Keys.character(vk, (mask & Keys.SHIFT) != 0);
        if (c != 0 && (mask & ~Keys.SHIFT) == 0) {
            to.commitText(String.valueOf(c), 1);
            return;
        }
        if (vk == 13 && mask == 0 && plain) {
            // Send, search and the like where the field asks for it, otherwise a new line.
            if (!sendDefaultEditorAction(true)) {
                if ((field.inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0) to.commitText("\n", 1);
                else Keys.stroke(to, Keys.android(vk), 0);
            }
            return;
        }
        // At the end of the text Android would move on to another field and the keyboard would go. Web pages handle arrows themselves.
        if (plain && mask == 0 && (vk == 37 || vk == 39) && !isWeb(field.inputType)) times = room(to, vk == 37, times);
        int code = Keys.android(vk);
        if (code != 0) for (int i = 0; i < times; i++) Keys.stroke(to, code, mask);
    }

    private static boolean isWeb(int type) {
        int variation = type & InputType.TYPE_MASK_VARIATION;
        return variation == InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            || variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS;
    }

    /** How many of these steps stay in the text. */
    private static int room(InputConnection to, boolean left, int steps) {
        CharSequence selected = to.getSelectedText(0);
        if (selected != null && selected.length() > 0) return steps;
        CharSequence rest = left ? to.getTextBeforeCursor(steps, 0) : to.getTextAfterCursor(steps, 0);
        return rest == null ? steps : Math.min(steps, rest.length());
    }

    private void write(String text) {
        InputConnection to = getCurrentInputConnection();
        if (to != null) to.commitText(text, 1);
    }

    // ---- Dialogs. They belong to the keyboard's window, a service has no other. ----

    private AlertDialog.Builder builder() {
        return new AlertDialog.Builder(new ContextThemeWrapper(this, light()
            ? android.R.style.Theme_DeviceDefault_Light_Dialog_Alert : android.R.style.Theme_DeviceDefault_Dialog_Alert));
    }

    private void show(AlertDialog.Builder what) {
        if (dialog != null) dialog.dismiss();
        dialog = what.create();
        Window window = dialog.getWindow();
        WindowManager.LayoutParams at = window.getAttributes();
        at.token = getWindow().getWindow().getAttributes().token;
        at.type = WindowManager.LayoutParams.TYPE_APPLICATION_ATTACHED_DIALOG;
        window.setAttributes(at);
        window.addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
        dialog.show();
    }

    /** What the page calls, on a thread of the WebView. */
    private final class Phone {
        private void active(Runnable action) {
            main.post(() -> {
                if (web != null && isInputViewShown()) action.run();
            });
        }

        @JavascriptInterface public String load(String key) { return prefs.getString(key, null); }
        @JavascriptInterface public void save(String key, String value) { prefs.edit().putString(key, value).apply(); }
        @JavascriptInterface public void settings() {
            active(() -> startActivity(new Intent(KeyboardService.this, SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)));
        }

        /** Is this a password? */
        @JavascriptInterface public boolean secret() { return secret; }
        /** What a key writes, for the editors in the page. */
        @JavascriptInterface public String character(int vk, boolean shift) {
            char c = Keys.character(vk, shift);
            return c == 0 ? "" : String.valueOf(c);
        }

        @JavascriptInterface public void bounds(float dock, boolean landscape, float l, float t, float r, float b) {
            main.post(() -> {
                if (web == null || landscape != (web.getWidth() > web.getHeight())) return;
                float now = dock > 0 && dock <= 1 ? dock : 0;
                if (now == docked && keys.left == l && keys.top == t && keys.right == r && keys.bottom == b) return;
                boolean other = (now == 0) != (docked == 0);
                docked = now;
                keys.set(l, t, r, b);
                if (other) strip();
                root.requestLayout();  // Android asks for the insets again
            });
        }

        @JavascriptInterface public void press(int vk, int mask, int times) {
            if (vk < 1 || vk > 254 || mask < 0 || mask > 15 || times < 1 || times > 100) return;
            active(() -> KeyboardService.this.press(vk, mask, times));
        }

        @JavascriptInterface public void text(String text) {
            if (text != null && !text.isEmpty() && text.length() <= LONGEST) active(() -> write(text));
        }

        // Straight into the field: Android's clipboard stays as it is, and it works in apps without Ctrl+V, too.
        @JavascriptInterface public void paste(String text) { text(text); }

        @JavascriptInterface public String readClipboard() {
            return textOf(clipboard.getPrimaryClip());
        }

        /** All that was copied lately, as [{text, at}]. */
        @JavascriptInterface public String clips() {
            noteClip();
            JSONArray out = new JSONArray();
            synchronized (clips) {
                try {
                    for (Object[] clip : clips) out.put(new JSONObject().put("text", clip[0]).put("at", clip[1]));
                } catch (JSONException impossible) {
                    throw new IllegalStateException(impossible);
                }
            }
            return out.toString();
        }

        @JavascriptInterface public void clearClips() {
            synchronized (clips) { clips.clear(); }
        }

        /** start, free (go on without the finger), stop or cancel. */
        @JavascriptInterface public void voice(String what, String language) {
            active(() -> {
                switch (what) {
                    case "start":
                        if (secret) voice.note(R.string.voice_secret);
                        else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
                            startActivity(new Intent(KeyboardService.this, MicrophoneActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                        else voice.start(language);
                        break;
                    case "free": voice.free(); break;
                    case "stop": voice.stop(); break;
                    default: voice.cancel();
                }
            });
        }

        @JavascriptInterface public void ime() {
            active(() -> {
                if (!switchToPreviousInputMethod() && !switchToNextInputMethod(false))
                    getSystemService(InputMethodManager.class).showInputMethodPicker();
            });
        }

        @JavascriptInterface public int keyboardTheme() { return theme(); }
        @JavascriptInterface public boolean lightKeyboard() { return light(); }
        @JavascriptInterface public void setKeyboardTheme(int mode) {
            if (mode < 0 || mode > 2) return;
            active(() -> {
                prefs.edit().putString(THEME, String.valueOf(mode)).apply();
                run("window.refreshKeyboardTheme?.()");
                strip();
            });
        }

        @JavascriptInterface public void about() {
            active(() -> show(builder().setTitle(R.string.app_name)
                .setMessage(getString(R.string.credit) + "\n\n" + getString(R.string.voice_credit) + "\n\n" + getString(R.string.help) + "\n\n" + getString(R.string.private_note))
                .setPositiveButton(R.string.source, (d, w) -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(SOURCE))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)))
                .setNegativeButton(R.string.close, null)));
        }
    }
}
