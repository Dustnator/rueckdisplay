package de.rueckdisplay.app;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import moe.shizuku.api.BinderContainer;

/** Shizuku übergibt hier seine Verbindung, sobald diese App startet. */
public class ShizukuProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    @Override public Bundle call(String method, String arg, Bundle extras) {
        if (extras == null || !"sendBinder".equals(method)) return new Bundle();
        extras.setClassLoader(BinderContainer.class.getClassLoader());
        BinderContainer b = extras.getParcelable("moe.shizuku.privileged.api.intent.extra.BINDER");
        if (b != null && b.binder != null) Shell.onBinder(b.binder, getContext().getPackageName());
        return new Bundle();
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
