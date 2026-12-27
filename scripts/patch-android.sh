#!/usr/bin/env bash
set -euo pipefail

PKG_DIR=android/app/src/main/java/com/ibra/fil4
GRADLE=android/app/build.gradle
MANIFEST=android/app/src/main/AndroidManifest.xml
RES=android/app/src/main/res

mkdir -p "$PKG_DIR"
cp overlay/MainActivity.java "$PKG_DIR/MainActivity.java"
cp overlay/IbraDriveAuthPlugin.java "$PKG_DIR/IbraDriveAuthPlugin.java"

# Google Authorization API (native Drive sign-in)
if ! grep -q "play-services-auth" "$GRADLE"; then
  sed -i '/^dependencies {/a\    implementation "com.google.android.gms:play-services-auth:21.2.0"' "$GRADLE"
fi

# البصمة الحقيقية (BiometricPrompt)
if ! grep -q "androidx.biometric" "$GRADLE"; then
  sed -i '/^dependencies {/a\    implementation "androidx.biometric:biometric:1.1.0"' "$GRADLE"
fi

# مفتاح توقيع ثابت: نفس SHA-1 مع كل تحديث (59:48:5E:69:81:27:BB:AB:3F:D1:3D:EA:1D:5A:44:17:BD:D8:76:0E)
if ! grep -q "ibra-fixed-signing" "$GRADLE"; then
cat >> "$GRADLE" <<'GRADLE_EOF'

// ibra-fixed-signing
android {
    signingConfigs {
        debug {
            def ibraKs = rootProject.file('../signing/debug.keystore')
            if (!ibraKs.exists()) {
                throw new GradleException('signing/debug.keystore not found: ' + ibraKs)
            }
            storeFile ibraKs
            storePassword 'android'
            keyAlias 'androiddebugkey'
            keyPassword 'android'
            storeType 'pkcs12'
        }
    }
}
GRADLE_EOF
fi

# أيقونة التطبيق (كتبان فالشاشة الرئيسية للهاتف)
if [ -f overlay/icons.zip ]; then
  unzip -o -q overlay/icons.zip -d "$RES"
  echo "launcher icons installed"
else
  echo "WARNING: overlay/icons.zip not found, default icon kept"
fi

# permission البصمة
if ! grep -q "USE_BIOMETRIC" "$MANIFEST"; then
  sed -i 's#<application#<uses-permission android:name="android.permission.USE_BIOMETRIC" />\n    <application#' "$MANIFEST"
fi

# permissions for local notifications / alarms
if ! grep -q "POST_NOTIFICATIONS" "$MANIFEST"; then
  sed -i 's#<application#<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />\n    <uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" />\n    <application#' "$MANIFEST"
fi
if ! grep -q "TTS_SERVICE" "$MANIFEST"; then
  sed -i 's#<application#<queries><intent><action android:name="android.intent.action.TTS_SERVICE" /></intent></queries>\n    <application#' "$MANIFEST"
fi
echo "patched ok"
