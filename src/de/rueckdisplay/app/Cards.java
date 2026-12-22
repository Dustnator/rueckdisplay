package de.rueckdisplay.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Karte mit Vorschaubild und Namen, für die Auswahl vorn und hinten. Maße in Pixeln. */
final class Cards {
    static LinearLayout card(Context c, Bitmap picture, String title, boolean selected, int w, final int radius, int text, int stroke) {
        int h = w * 596 / 976;
        FrameLayout f = new FrameLayout(c);
        f.setBackgroundColor(0xFF20244A);
        f.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radius); }
        });
        f.setClipToOutline(true);
        if (picture != null) {
            ImageView i = new ImageView(c);
            i.setScaleType(ImageView.ScaleType.CENTER_CROP);
            i.setImageBitmap(picture);
            f.addView(i, new FrameLayout.LayoutParams(-1, -1));
        } else {
            TextView plus = label(c, "+", h / 3);
            f.addView(plus, new FrameLayout.LayoutParams(-1, -1));
        }
        GradientDrawable line = new GradientDrawable();
        line.setColor(Color.TRANSPARENT);
        line.setCornerRadius(radius);
        line.setStroke(selected ? stroke : Math.max(1, stroke / 4), selected ? Color.WHITE : 0x40FFFFFF);
        f.setForeground(line);
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.addView(f, new LinearLayout.LayoutParams(w, h));
        TextView t = label(c, selected ? "✓ " + title : title, text);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(0, text / 2, 0, 0);
        l.addView(t, new LinearLayout.LayoutParams(w, -2));
        l.setContentDescription(title + (selected ? ", ausgewählt" : ""));
        return l;
    }

    static TextView label(Context c, String s, int px) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px);
        return t;
    }

    private Cards() {}
}
