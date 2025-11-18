package com.example.todo.profile;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

public class ProfileStore {
    private static final String PREF = "profile";
    private static final String K_NAME = "name";
    private static final String K_PHOTO = "photoUri";

    private final SharedPreferences sp;

    public ProfileStore(Context ctx) {
        sp = ctx.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public String getName() { return sp.getString(K_NAME, "Your name"); }
    public void setName(String name) { sp.edit().putString(K_NAME, name).apply(); }

    public Uri getPhotoUri() {
        String s = sp.getString(K_PHOTO, null);
        return s != null ? Uri.parse(s) : null;
    }
    public void setPhotoUri(Uri uri) {
        if (uri == null) sp.edit().remove(K_PHOTO).apply();
        else sp.edit().putString(K_PHOTO, uri.toString()).apply();
    }
}