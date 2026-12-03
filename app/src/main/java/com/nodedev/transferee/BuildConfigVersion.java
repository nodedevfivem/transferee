package com.nodedev.transferee;

import android.content.Context;
import android.content.pm.PackageInfo;

/** Reads the app's version name (avoids depending on generated BuildConfig). */
final class BuildConfigVersion {
    private BuildConfigVersion() { }

    static String name(Context c) {
        try {
            PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return p.versionName == null ? "1" : p.versionName;
        } catch (Exception e) {
            return "1";
        }
    }
}
