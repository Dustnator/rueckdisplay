package de.rueckdisplay.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;

/** Farbe selbst wählen: Farbfeld, Vorschläge aus dem Bild und ein Feld für den genauen Wert. */
final class Mixer extends LinearLayout {
    private final Spectrum field;
    private final EditText value;
    private final Spectrum.Pick pick;
    private int now;

    /** picture: Bild des Hauptscreens oder null. */
    Mixer(Context c, Bitmap picture, Spectrum.Pick p) {
        super(c);
        pick = p;
        setOrientation(VERTICAL);
        setFocusableInTouchMode(true); // sonst nimmt sich das Textfeld von selbst den Fokus
        setPadding(Ui.dp(c, 18), Ui.dp(c, 6), Ui.dp(c, 18), Ui.dp(c, 18));
        field = new Spectrum(c, Ink.WHITE, new Spectrum.Pick() { public void color(int x, boolean done) { now = x; write(); pick.color(x, done); }});
        addView(field, new LayoutParams(-1, -2));
        if (picture != null) hints(c, Backdrop.palette(picture));

        value = new EditText(c);
        value.setTextSize(16);
        value.setTextColor(Ui.TEXT);
        value.setTypeface(Fonts.bold(c));
        value.setGravity(Gravity.CENTER);
        value.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        value.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
        value.setBackground(Ui.plate(Ui.LINE, Ui.dp(c, 14)));
        value.setPadding(0, Ui.dp(c, 12), 0, Ui.dp(c, 12));
        value.setContentDescription(Lang.of("Farbwert", "Color value"));
        value.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int d) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int d) {}
            @Override public void afterTextChanged(Editable s) {
                String x = s.toString().replace("#", "");
                if (x.matches("[0-9a-fA-F]{6}") && Integer.parseInt(x, 16) != (now & 0xFFFFFF)) choose(0xFF000000 | Integer.parseInt(x, 16));
            }
        });
        LayoutParams q = new LayoutParams(-1, -2);
        q.topMargin = Ui.dp(c, 12);
        addView(value, q);
        set(Ink.WHITE);
    }

    private void hints(Context c, int[] found) {
        if (found.length == 0) return;
        LayoutParams q = new LayoutParams(-1, -2);
        q.topMargin = Ui.dp(c, 14);
        addView(Ui.label(c, Lang.of("Aus dem Bild", "From the picture"), 13, Ui.GRAY, Fonts.plain(c)), q);
        LinearLayout row = new LinearLayout(c);
        for (int i = 0; i < 6; i++) {
            final int x = i < found.length ? found[i] : 0;
            row.addView(x == 0 ? new View(c) : new Dot(c, x, Lang.of("Farbe aus dem Bild ", "Color from the picture ") + hex(x), new OnClickListener() { public void onClick(View v) { choose(x); }}),
                    new LayoutParams(0, Ui.dp(c, 52), 1));
        }
        addView(row, new LayoutParams(-1, -2));
    }

    private void choose(int c) { set(c); pick.color(c, true); }
    /** Von außen gewählt, zum Beispiel über einen der Punkte. */
    void set(int c) {
        if (c == now) return;
        now = c;
        field.set(c);
        write();
    }
    private void write() { if (!value.getText().toString().equalsIgnoreCase(hex(now))) value.setText(hex(now)); }

    static String hex(int c) { return String.format("#%06X", c & 0xFFFFFF); }
}
