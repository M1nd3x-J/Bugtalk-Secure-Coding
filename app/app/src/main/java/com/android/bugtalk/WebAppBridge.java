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

    // 본문 안 버튼에서 앱 토스트 띄우기
    @JavascriptInterface
    public void showToast(String message) {
        mainHandler.post(() -> Toast.makeText(context, message, Toast.LENGTH_SHORT).show());
    }

    // 본문 안 이벤트 버튼이 서버 API를 부를 때 쓰는 로그인 토큰
    @JavascriptInterface
    public String getToken() {
        return ApiClient.getToken();
    }
}