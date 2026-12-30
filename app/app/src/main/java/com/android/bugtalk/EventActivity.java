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
        eventWeb.setWebViewClient(new WebViewClient());
        eventWeb.addJavascriptInterface(new WebAppBridge(this), "BugTalk");
    }

    private String getEventUrl(Intent intent) {
        String url;
        Uri data = intent.getData();
        if (data != null) {
            url = data.getQueryParameter("url");
        } else {
            url = intent.getStringExtra("url");
        }
        if (url == null) return null;
        if (url.startsWith("/")) {
            return ApiClient.BASE_URL + url;
        }
        if (url.startsWith(ApiClient.BASE_URL + "/") || url.equals(ApiClient.BASE_URL)) {
            return url;
        }
        return null;
    }
}