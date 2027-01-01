// PC Keyboard. GPL v3, see LICENSE. Only for the tests: it logs the text of its own fields, which holds nothing but what the test types.
package org.pckeyboard.test;

import android.app.Activity;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.Log;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

public final class TestActivity extends Activity {
    private static final String TAG = "PckTest";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        // The test must not change the tablet's own setting of the rotation.
        if (getIntent().hasExtra("turn")) setRequestedOrientation(getIntent().getIntExtra("turn", -1));
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(30, 30, 30, 30);
        int text = InputType.TYPE_CLASS_TEXT;
        String only = getIntent().getStringExtra("field");
        if (only == null) only = "lines";
        EditText field = new EditText(this) {
            @Override protected void onSelectionChanged(int start, int end) {
                super.onSelectionChanged(start, end);
                Log.i(TAG, "sel " + start + " " + end);
            }
        };
        field.setHint(only);
        field.setInputType(only.equals("password") ? text | InputType.TYPE_TEXT_VARIATION_PASSWORD
            : only.equals("send") ? text : text | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        if (only.equals("send")) field.setImeOptions(EditorInfo.IME_ACTION_SEND);
        field.setOnEditorActionListener((v, action, event) -> {
            Log.i(TAG, "action " + action);
            return only().equals("send");
        });
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                Log.i(TAG, "text " + s.toString().replace("\n", "\\n").replace("\t", "\\t"));
            }
        });
        Button beside = new Button(this);
        beside.setText("touch me");
        beside.setOnClickListener(v -> Log.i(TAG, "button"));
        beside.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int[] at = new int[2];
            v.getLocationOnScreen(at);
            Log.i(TAG, "at " + (at[0] + 150) + " " + (at[1] + v.getHeight() / 2));
            field.getLocationOnScreen(at);
            Log.i(TAG, "field " + (at[0] + field.getWidth() / 2) + " " + (at[1] + field.getHeight() / 2));
        });
        list.addView(field);
        list.addView(beside);
        setContentView(list);
        field.requestFocus();
    }

    private String only() {
        String field = getIntent().getStringExtra("field");
        return field == null ? "lines" : field;
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getAction() == KeyEvent.ACTION_DOWN)
            Log.i(TAG, "key " + KeyEvent.keyCodeToString(e.getKeyCode()) + " meta " + Integer.toHexString(e.getMetaState()));
        return super.dispatchKeyEvent(e);
    }
}
