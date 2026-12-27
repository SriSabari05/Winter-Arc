package com.winterarc.inksignal;

import android.Manifest;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import androidx.core.app.ActivityCompat;

import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    private String pendingRoute = null;
    private static final int REQ_NOTIF = 4041;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ArcNotificationHelper.ensureChannel(getApplicationContext());
        handleIntent(getIntent());
        registerWidgetBridge();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
        dispatchPendingRoute();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (this.bridge != null && this.bridge.getWebView() != null) {
            WebView wv = this.bridge.getWebView();
            wv.post(() -> wv.evaluateJavascript("window.__arcSync && window.__arcSync();", null));
            dispatchPendingRoute();
        }
    }

    private void handleIntent(Intent intent) {
        if (intent != null && intent.hasExtra("arc_route")) {
            pendingRoute = intent.getStringExtra("arc_route");
        }
    }

    private void dispatchPendingRoute() {
        if (pendingRoute != null && this.bridge != null && this.bridge.getWebView() != null) {
            final String r = pendingRoute.replaceAll("[^a-zA-Z0-9_:-]", "");
            pendingRoute = null;
            WebView wv = this.bridge.getWebView();
            wv.postDelayed(() -> wv.evaluateJavascript("window.__arcRoute && window.__arcRoute('" + r + "');", null), 150);
        }
    }

    private void registerWidgetBridge() {
        if (this.bridge != null && this.bridge.getWebView() != null) {
            this.bridge.getWebView().addJavascriptInterface(new ArcWidgetJsBridge(), "ArcWidgetBridge");
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTIF && this.bridge != null && this.bridge.getWebView() != null) {
            boolean ok = ArcNotificationHelper.hasPermission(getApplicationContext());
            this.bridge.getWebView().post(() ->
                    this.bridge.getWebView().evaluateJavascript("window.__arcNotifPerm && window.__arcNotifPerm(" + ok + ");", null)
            );
        }
    }

    public class ArcWidgetJsBridge {
        @JavascriptInterface
        public void syncState(String json) {
            WidgetStore.saveState(getApplicationContext(), json);
        }

        @JavascriptInterface
        public String pullPendingActions() {
            return WidgetStore.pullPendingActions(getApplicationContext());
        }

        @JavascriptInterface
        public String consumeInitialRoute() {
            String r = pendingRoute;
            pendingRoute = null;
            return r != null ? r : "";
        }

        @JavascriptInterface
        public void syncReminders(String json) {
            ArcNotificationHelper.saveAndSchedule(getApplicationContext(), json);
        }

        @JavascriptInterface
        public boolean hasNotificationPermission() {
            return ArcNotificationHelper.hasPermission(getApplicationContext());
        }

        @JavascriptInterface
        public String requestNotificationPermission() {
            if (ArcNotificationHelper.hasPermission(getApplicationContext())) {
                return "granted";
            }
            if (Build.VERSION.SDK_INT >= 33) {
                runOnUiThread(() -> ActivityCompat.requestPermissions(
                        MainActivity.this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        REQ_NOTIF
                ));
                return "prompted";
            }
            return "granted";
        }

        @JavascriptInterface
        public void testNotification(String title, String body, String route) {
            ArcNotificationHelper.showNotification(
                    getApplicationContext(),
                    (int) (System.currentTimeMillis() % 100000) + 9000,
                    title != null ? title : "ARC",
                    body != null ? body : "Custom notification test",
                    route != null ? route : "today"
            );
        }
    }
}
