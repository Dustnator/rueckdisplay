package de.rueckdisplay.app;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Nebeneinander liegende Möglichkeiten, eine davon ist gewählt. */
final class Choice extends LinearLayout {
    interface Pick { void at(int i); }
    private final String[] names; // zum Vorlesen

    Choice(Context c, String[] shown, String[] names, final Pick p) {
        super(c);
        this.names = names;
        int edge = Ui.dp(c, 3);
        setPadding(edge, edge, edge, edge);
        setBackground(Ui.plate(Ui.TILE, Ui.dp(c, 13)));
        for (int i = 0; i < shown.length; i++) {
            final int k = i;
            TextView t = Ui.label(c, shown[i], 14, Ui.GRAY, Fonts.bold(c));
            t.setGravity(Gravity.CENTER);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setPadding(edge * 2, 0, edge * 2, 0);
            t.setOnClickListener(new OnClickListener() { public void onClick(View v) { p.at(k); }});
            addView(t, new LayoutParams(0, Ui.dp(c, 38), 1));
        }
    }

    void set(int now) {
        for (int i = 0; i < names.length; i++) {
            TextView t = (TextView) getChildAt(i);
            t.setTextColor(i == now ? Ui.TEXT : Ui.GRAY);
            t.setBackground(i == now ? Ui.plate(Ui.RAISED, Ui.dp(getContext(), 10)) : null);
            Ui.say(t, names[i], i == now);
        }
    }
}
