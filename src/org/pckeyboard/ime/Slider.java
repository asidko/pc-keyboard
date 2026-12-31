// PC Keyboard. GPL v3, see LICENSE.
package org.pckeyboard.ime;

import android.content.Context;
import android.preference.Preference;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.function.IntConsumer;

/** A line of the settings with a slider in it. The keyboard follows while it moves. */
@SuppressWarnings("deprecation")
final class Slider extends Preference {
    private final int min, max, step;
    private final IntConsumer changed;
    private int value;

    Slider(Context context, int title, String more, int min, int max, int step, int value, IntConsumer changed) {
        super(context);
        this.min = min;
        this.max = max;
        this.step = step;
        this.value = Math.max(min, Math.min(value, max));
        this.changed = changed;
        setPersistent(false);
        setSelectable(false);
        setTitle(title);
        setSummary(more);
    }

    @Override protected View onCreateView(ViewGroup parent) {
        View line = super.onCreateView(parent);
        // Below the title and the summary, in the same column.
        ViewGroup column = (ViewGroup) line.findViewById(android.R.id.title).getParent();
        LinearLayout row = new LinearLayout(getContext());
        row.setId(R.id.slider);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        SeekBar bar = new SeekBar(getContext());
        int pad = Math.round(8 * getContext().getResources().getDisplayMetrics().density);
        bar.setPadding(pad, pad, pad, pad);
        row.addView(bar, new LinearLayout.LayoutParams(0, -2, 1));
        TextView number = new TextView(getContext());
        number.setMinWidth(7 * pad);
        number.setGravity(android.view.Gravity.END);
        row.addView(number);
        android.widget.RelativeLayout.LayoutParams at = new android.widget.RelativeLayout.LayoutParams(-1, -2);
        at.addRule(android.widget.RelativeLayout.BELOW, android.R.id.summary);
        column.addView(row, column instanceof android.widget.RelativeLayout ? at : new LinearLayout.LayoutParams(-1, -2));
        return line;
    }

    @Override protected void onBindView(View view) {
        super.onBindView(view);
        LinearLayout row = view.findViewById(R.id.slider);
        SeekBar bar = (SeekBar) row.getChildAt(0);
        TextView number = (TextView) row.getChildAt(1);
        bar.setOnSeekBarChangeListener(null);
        bar.setMax((max - min) / step);
        bar.setProgress((value - min) / step);
        bar.setContentDescription(getTitle());
        number.setText(value + " px");
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int progress, boolean user) {
                if (!user) return;
                value = min + progress * step;
                number.setText(value + " px");
                changed.accept(value);
            }

            @Override public void onStartTrackingTouch(SeekBar b) { }
            @Override public void onStopTrackingTouch(SeekBar b) { }
        });
    }
}
