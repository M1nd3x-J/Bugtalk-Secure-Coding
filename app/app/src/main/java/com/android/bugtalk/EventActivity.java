package com.android.bugtalk;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class EventActivity extends AppCompatActivity {
    private WebView eventWeb;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_event);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        eventWeb = findViewById(R.id.event_web);
        findViewById(R.id.back_btn).setOnClickListener(v -> finish());

        setupWebView();

        String url = getEventUrl(getIntent());
        if (url != null) {
            eventWeb.loadUrl(url);
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupWebView() {
        eventWeb.getSettings().setJavaScriptEnabled(true);
        eventWeb.setWebViewClient(new WebViewClient());   // 페이지 안 링크를 눌러도 브라우저가 아니라 여기서 열기
        eventWeb.addJavascriptInterface(new WebAppBridge(this), "BugTalk");   // 출석 버튼이 토큰을 받을 수 있게
    }

    // 앱 안에서 열면 extra "url", 딥링크로 열면 bugtalk://event?url=... 의 url 값
    private String getEventUrl(Intent intent) {
        String url;
        Uri data = intent.getData();
        if (data != null) {
            url = data.getQueryParameter("url");   // 딥링크로 전달된 값
        } else {
            url = intent.getStringExtra("url");
        }
        if (url == null) return null;
        // [시큐어] V16: 1차 도메인(앱 서버)만 허용 — 외부 URL 로딩 차단
        if (url.startsWith("/")) {
            return ApiClient.BASE_URL + url;
        }
        if (url.startsWith(ApiClient.BASE_URL + "/") || url.equals(ApiClient.BASE_URL)) {
            return url;
        }
        return null;
    }
}