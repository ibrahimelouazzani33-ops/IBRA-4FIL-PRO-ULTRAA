package com.ibra.fil4;

import android.app.Activity;
import android.content.Intent;
import android.content.IntentSender;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.google.android.gms.auth.api.identity.AuthorizationRequest;
import com.google.android.gms.auth.api.identity.AuthorizationResult;
import com.google.android.gms.auth.api.identity.Identity;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.common.api.Scope;

import java.util.Collections;

@CapacitorPlugin(name = "IbraDriveAuth")
public class IbraDriveAuthPlugin extends Plugin {
    static final int REQ_AUTH = 7411;
    static PluginCall pending = null;

    @PluginMethod
    public void getToken(final PluginCall call) {
        Boolean interactiveObj = call.getBoolean("interactive", false);
        final boolean interactive = interactiveObj != null && interactiveObj;
        AuthorizationRequest request = AuthorizationRequest.builder()
                .setRequestedScopes(Collections.singletonList(new Scope("https://www.googleapis.com/auth/drive.appdata")))
                .build();
        Identity.getAuthorizationClient(getActivity())
                .authorize(request)
                .addOnSuccessListener(result -> {
                    if (result.hasResolution()) {
                        if (!interactive) {
                            call.reject("needs_consent");
                            return;
                        }
                        try {
                            pending = call;
                            getActivity().startIntentSenderForResult(
                                    result.getPendingIntent().getIntentSender(),
                                    REQ_AUTH, null, 0, 0, 0, null);
                        } catch (IntentSender.SendIntentException e) {
                            pending = null;
                            call.reject("resolution_failed");
                        }
                    } else {
                        resolveWith(call, result);
                    }
                })
                .addOnFailureListener(e -> rejectWith(call, e));
    }

    @PluginMethod
    public void appInfo(final PluginCall call) {
        try {
            android.content.pm.PackageInfo pi = getContext().getPackageManager()
                    .getPackageInfo(getContext().getPackageName(), android.content.pm.PackageManager.GET_SIGNATURES);
            byte[] sig = pi.signatures[0].toByteArray();
            byte[] d = java.security.MessageDigest.getInstance("SHA-1").digest(sig);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < d.length; i++) {
                if (i > 0) sb.append(':');
                sb.append(String.format("%02X", d[i]));
            }
            JSObject out = new JSObject();
            out.put("package", getContext().getPackageName());
            out.put("sha1", sb.toString());
            call.resolve(out);
        } catch (Exception e) {
            call.reject("appinfo_failed: " + e.getMessage());
        }
    }

    @PluginMethod
    public void openAppSettings(final PluginCall call) {
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(android.net.Uri.parse("package:" + getContext().getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            call.resolve();
        } catch (Exception e) {
            call.reject("open_failed: " + e.getMessage());
        }
    }

    @PluginMethod
    public void batteryStatus(final PluginCall call) {
        boolean ignoring = true;
        try {
            if (android.os.Build.VERSION.SDK_INT >= 23) {
                android.os.PowerManager pm = (android.os.PowerManager) getContext().getSystemService(android.content.Context.POWER_SERVICE);
                ignoring = pm != null && pm.isIgnoringBatteryOptimizations(getContext().getPackageName());
            }
        } catch (Exception e) {
            ignoring = false;
        }
        JSObject out = new JSObject();
        out.put("ignoring", ignoring);
        call.resolve(out);
    }

    @PluginMethod
    public void openBatterySettings(final PluginCall call) {
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            call.resolve();
        } catch (Exception e) {
            call.reject("open_failed: " + e.getMessage());
        }
    }

    @PluginMethod
    public void openAutoStart(final PluginCall call) {
        String[][] targets = new String[][] {
            {"com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
            {"com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
            {"com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"},
            {"com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
            {"com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"},
            {"com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"},
            {"com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"},
            {"com.asus.mobilemanager", "com.asus.mobilemanager.powersaver.PowerSaverSettings"},
            {"com.transsion.phonemaster", "com.itel.autobootmanager.activity.AutoBootMgrActivity"}
        };
        for (int n = 0; n < targets.length; n++) {
            try {
                Intent i = new Intent();
                i.setComponent(new android.content.ComponentName(targets[n][0], targets[n][1]));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(i);
                JSObject out = new JSObject();
                out.put("opened", "oem");
                call.resolve(out);
                return;
            } catch (Exception ignored) {
                // try the next vendor screen
            }
        }
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(android.net.Uri.parse("package:" + getContext().getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            JSObject out = new JSObject();
            out.put("opened", "app_settings");
            call.resolve(out);
        } catch (Exception e) {
            call.reject("open_failed: " + e.getMessage());
        }
    }

    @PluginMethod
    public void biometricStatus(final PluginCall call) {
        JSObject out = new JSObject();
        try {
            int r = androidx.biometric.BiometricManager.from(getContext())
                    .canAuthenticate(androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK);
            String s;
            if (r == androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS) {
                s = "available";
            } else if (r == androidx.biometric.BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED) {
                s = "none_enrolled";
            } else if (r == androidx.biometric.BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE) {
                s = "no_hardware";
            } else if (r == androidx.biometric.BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE) {
                s = "hw_unavailable";
            } else {
                s = "unavailable_" + r;
            }
            out.put("status", s);
            out.put("available", r == androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS);
        } catch (Throwable e) {
            out.put("status", "error");
            out.put("available", false);
            out.put("error", String.valueOf(e.getMessage()));
        }
        call.resolve(out);
    }

    @PluginMethod
    public void biometricAuth(final PluginCall call) {
        final String title = call.getString("title", "IBRA 4FIL PRO");
        final String subtitle = call.getString("subtitle", "");
        final String negative = call.getString("negative", "Cancel");
        final androidx.appcompat.app.AppCompatActivity act = getActivity();
        if (act == null) {
            call.reject("bio_no_activity");
            return;
        }
        act.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    java.util.concurrent.Executor executor = androidx.core.content.ContextCompat.getMainExecutor(act);
                    androidx.biometric.BiometricPrompt prompt = new androidx.biometric.BiometricPrompt(act, executor,
                            new androidx.biometric.BiometricPrompt.AuthenticationCallback() {
                                @Override
                                public void onAuthenticationSucceeded(androidx.biometric.BiometricPrompt.AuthenticationResult result) {
                                    JSObject out = new JSObject();
                                    out.put("ok", true);
                                    call.resolve(out);
                                }

                                @Override
                                public void onAuthenticationError(int errorCode, CharSequence errString) {
                                    call.reject("bio_error_" + errorCode + ": " + errString, "bio_" + errorCode);
                                }
                            });
                    androidx.biometric.BiometricPrompt.PromptInfo.Builder builder = new androidx.biometric.BiometricPrompt.PromptInfo.Builder()
                            .setTitle(title)
                            .setNegativeButtonText(negative)
                            .setAllowedAuthenticators(androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK);
                    if (subtitle != null && subtitle.length() > 0) {
                        builder.setSubtitle(subtitle);
                    }
                    prompt.authenticate(builder.build());
                } catch (Throwable e) {
                    call.reject("bio_exception: " + e.getMessage());
                }
            }
        });
    }

    private android.speech.tts.TextToSpeech tts;

    @PluginMethod
    public void speak(final PluginCall call) {
        if (tts != null) { say(call); return; }
        tts = new android.speech.tts.TextToSpeech(getContext(), status -> {
            if (status == android.speech.tts.TextToSpeech.SUCCESS) { say(call); } else { tts = null; call.reject("tts_unavailable"); }
        });
    }

    private void say(PluginCall call) {
        tts.setLanguage(new java.util.Locale("ar"));
        tts.setPitch(call.getFloat("pitch", 1f));
        android.os.Bundle params = new android.os.Bundle();
        params.putFloat(android.speech.tts.TextToSpeech.Engine.KEY_PARAM_VOLUME, call.getFloat("volume", 1f));
        tts.speak(call.getString("text", ""), android.speech.tts.TextToSpeech.QUEUE_FLUSH, params, "braimo");
        call.resolve();
    }

    private static void rejectWith(PluginCall call, Exception e) {
        int code = (e instanceof ApiException) ? ((ApiException) e).getStatusCode() : -1;
        call.reject("api_" + code + ": " + e.getMessage(), "api_" + code);
    }

    private static void resolveWith(PluginCall call, AuthorizationResult result) {
        String token = result.getAccessToken();
        if (token == null) {
            call.reject("no_token");
            return;
        }
        JSObject out = new JSObject();
        out.put("accessToken", token);
        call.resolve(out);
    }

    static void handleResult(Activity activity, int resultCode, Intent data) {
        PluginCall call = pending;
        pending = null;
        if (call == null) return;
        if (data != null) {
            try {
                AuthorizationResult result = Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(data);
                if (result != null && result.getAccessToken() != null) {
                    resolveWith(call, result);
                    return;
                }
            } catch (Exception e) {
                rejectWith(call, e);
                return;
            }
        }
        call.reject("user_cancelled rc=" + resultCode + " data=" + (data != null));
    }
}
