#!/usr/bin/env bash
set -euo pipefail
PKG_DIR=android/app/src/main/java/com/ibra/fil4
mkdir -p "$PKG_DIR"
cp overlay/MainActivity.java "$PKG_DIR/MainActivity.java"
cp overlay/IbraDriveAuthPlugin.java "$PKG_DIR/IbraDriveAuthPlugin.java"

# Google Authorization API (native Drive sign-in)
sed -i '/^dependencies {/a\    implementation "com.google.android.gms:play-services-auth:21.2.0"' android/app/build.gradle

# permissions for local notifications / alarms
MANIFEST=android/app/src/main/AndroidManifest.xml
if ! grep -q "POST_NOTIFICATIONS" "$MANIFEST"; then
  sed -i 's#<application#<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />\n    <uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" />\n    <application#' "$MANIFEST"
fi
echo "patched ok"
