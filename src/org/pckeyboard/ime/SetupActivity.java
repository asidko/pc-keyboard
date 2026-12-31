// PC Keyboard. GPL v3, see LICENSE.
package org.pckeyboard.ime;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** How to switch the keyboard on, a field to try it, and where it comes from. */
public final class SetupActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        int gap = Math.round(16 * getResources().getDisplayMetrics().density);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(gap, gap, gap, gap);
        button(list, R.string.enable, v -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        button(list, R.string.choose, v -> getSystemService(InputMethodManager.class).showInputMethodPicker());
        EditText field = new EditText(this);
        field.setHint(R.string.try_it);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setSaveEnabled(false);
        field.setMinLines(3);
        field.setGravity(Gravity.TOP);
        list.addView(field);
        text(list, getString(R.string.help));
        text(list, getString(R.string.private_note));
        text(list, getString(R.string.credit));
        button(list, R.string.source, v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(KeyboardService.SOURCE))));
        ScrollView all = new ScrollView(this);
        all.addView(list);
        setContentView(all);
    }

    private void button(LinearLayout list, int name, View.OnClickListener action) {
        Button b = new Button(this);
        b.setText(name);
        b.setAllCaps(false);
        b.setOnClickListener(action);
        list.addView(b);
    }

    private void text(LinearLayout list, String what) {
        TextView t = new TextView(this);
        t.setText(what);
        t.setTextSize(15);
        t.setPadding(0, list.getPaddingTop(), 0, 0);
        list.addView(t);
    }
}
