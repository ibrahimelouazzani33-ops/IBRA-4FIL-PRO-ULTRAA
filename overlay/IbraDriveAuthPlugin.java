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
                .addOnFailureListener(e -> call.reject("auth_failed: " + e.getMessage()));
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
        if (resultCode != Activity.RESULT_OK || data == null) {
            call.reject("user_cancelled");
            return;
        }
        try {
            AuthorizationResult result = Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(data);
            resolveWith(call, result);
        } catch (Exception e) {
            call.reject("auth_failed: " + e.getMessage());
        }
    }
}
