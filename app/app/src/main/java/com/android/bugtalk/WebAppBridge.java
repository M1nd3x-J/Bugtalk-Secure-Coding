package com.android.bugtalk;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;
import android.widget.Toast;

public class WebAppBridge {
    private final Context context;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public WebAppBridge(Context context) {
        this.context = context;
    }

    @JavascriptInterface
    public void showToast(String message) {
        mainHandler.post(() -> Toast.makeText(context, message, Toast.LENGTH_SHORT).show());
    }

    @JavascriptInterface
    public String getToken() {
        return ApiClient.getToken();
    }
}