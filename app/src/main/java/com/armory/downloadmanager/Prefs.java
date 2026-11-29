package com.armory.downloadmanager;

import android.content.Context;
import android.content.SharedPreferences;

/** User settings. */
final class Prefs {
    private final SharedPreferences store;

    Prefs(Context context) {
        store = context.getSharedPreferences("armory", Context.MODE_PRIVATE);
    }

    int connections() { return store.getInt("connections", 16); }
    void connections(int v) { store.edit().putInt("connections", v).apply(); }

    int parallel() { return store.getInt("parallel", 3); }
    void parallel(int v) { store.edit().putInt("parallel", v).apply(); }

    boolean wifiOnly() { return store.getBoolean("wifiOnly", false); }
    void wifiOnly(boolean v) { store.edit().putBoolean("wifiOnly", v).apply(); }

    long speedLimit() { return store.getLong("speedLimit", 0); }
    void speedLimit(long v) { store.edit().putLong("speedLimit", v).apply(); }

    boolean adBlock() { return store.getBoolean("adBlock", true); }
    void adBlock(boolean v) { store.edit().putBoolean("adBlock", v).apply(); }

    boolean vpnAppOnly() { return store.getBoolean("vpnAppOnly", false); }
    void vpnAppOnly(boolean v) { store.edit().putBoolean("vpnAppOnly", v).apply(); }

    int accent() { return store.getInt("accent", 0); }
    void accent(int v) { store.edit().putInt("accent", v).apply(); }

    String streams() { return store.getString("streams", "[]"); }
    void streams(String v) { store.edit().putString("streams", v).apply(); }
}
