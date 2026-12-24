package de.rueckdisplay.app;

import android.os.Bundle;
import android.view.Gravity;
import android.widget.TextView;

/** Vorschau auf dem Hauptdisplay: das Rückdisplay groß und zum Antippen. */
public class PreviewActivity extends Page {
    private Phone phone;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Scene s = Scene.current(this);
        phone = new Phone(this, true);
        phone.use(s);
        root.addView(phone);
        TextView name = add(Ui.label(this, s.title(), 34, Ui.TEXT, Fonts.title(this)), 4), hint = text(t("Tippe auf das Display: So reagiert die Animation.", "Tap the display to see how the animation reacts."));
        name.setGravity(Gravity.CENTER);
        hint.setGravity(Gravity.CENTER);
        add(Ui.pill(this, t("Fertig", "Done"), true, new Runnable() { public void run() { finish(); }}), 28);
        fill(root);
    }
    @Override void inset(int top) { phone.space(top + getResources().getDisplayMetrics().heightPixels / 8); }
    @Override void changed(String key) {}
    @Override protected void onStart() { super.onStart(); phone.play(true); }
    @Override protected void onStop() { super.onStop(); phone.play(false); }
    @Override protected void onDestroy() { super.onDestroy(); phone.close(); }
}
