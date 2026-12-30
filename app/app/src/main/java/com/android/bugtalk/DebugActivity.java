package com.android.bugtalk;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Map;

public class DebugActivity extends AppCompatActivity {
    // 앱이 쓰는 SharedPreferences 파일 이름들
    private static final String[] PREF_FILES = {"bugtalk_prefs", "bugtalk_bio", "bugtalk_notice", "bugtalk_debug"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_debug);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        TextView serverUrl = findViewById(R.id.server_url);
        TextView appVersion = findViewById(R.id.app_version);
        TextView buildType = findViewById(R.id.build_type);
        MaterialSwitch skipSecurity = findViewById(R.id.skip_security);

        serverUrl.setText(ApiClient.BASE_URL);
        appVersion.setText(BuildConfig.VERSION_NAME);
        buildType.setText(BuildConfig.BUILD_TYPE);

        skipSecurity.setChecked(DevConfig.isSkipSecurity(this));
        skipSecurity.setOnCheckedChangeListener((button, checked) ->
                DevConfig.setSkipSecurity(this, checked));

        findViewById(R.id.back_btn).setOnClickListener(v -> finish());
        // [시큐어 코딩] V02: 하드코딩 자격증명으로 바로 로그인하던 기능 제거(서버 백도어 자체는 테마3)
        findViewById(R.id.admin_login_btn).setVisibility(android.view.View.GONE);
        findViewById(R.id.saved_data_btn).setOnClickListener(v -> showSavedData());
    }

    // [취약점 심기] 앱이 저장한 값을 전부 보여 주기
    private void showSavedData() {
        StringBuilder sb = new StringBuilder();
        for (String name : PREF_FILES) {
            sb.append('[').append(name).append("]\n");
            Map<String, ?> all = getSharedPreferences(name, MODE_PRIVATE).getAll();
            for (Map.Entry<String, ?> entry : all.entrySet()) {
                sb.append(entry.getKey()).append(" = ").append(entry.getValue()).append('\n');
            }
            sb.append('\n');
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dev_saved_data)
                .setMessage(sb.toString().trim())
                .setPositiveButton(R.string.btn_ok, null)
                .show();
    }
}
