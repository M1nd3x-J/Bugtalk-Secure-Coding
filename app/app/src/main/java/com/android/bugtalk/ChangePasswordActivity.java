package com.android.bugtalk;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONException;
import org.json.JSONObject;

public class ChangePasswordActivity extends AppCompatActivity {
    private EditText inputCurrentPass;
    private EditText inputNewPass;
    private EditText inputNewPassConfirm;
    private Button changeBtn;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_change_password);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        inputCurrentPass = findViewById(R.id.input_current_pass);
        inputNewPass = findViewById(R.id.input_new_pass);
        inputNewPassConfirm = findViewById(R.id.input_new_pass_confirm);
        changeBtn = findViewById(R.id.change_btn);

        findViewById(R.id.back_btn).setOnClickListener(v -> finish());
        changeBtn.setOnClickListener(v -> changePassword());
    }

    private void changePassword() {
        String current = inputCurrentPass.getText().toString();
        String newPass = inputNewPass.getText().toString();
        String confirm = inputNewPassConfirm.getText().toString();

        if (current.isEmpty() || newPass.isEmpty() || confirm.isEmpty()) {
            Toast.makeText(this, R.string.msg_empty_password, Toast.LENGTH_SHORT).show();
            return;
        }
        if (newPass.length() < 8) {
            Toast.makeText(this, R.string.msg_password_short, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!newPass.equals(confirm)) {
            Toast.makeText(this, R.string.msg_password_mismatch, Toast.LENGTH_SHORT).show();
            return;
        }

        JSONObject body = new JSONObject();
        try {
            // [시큐어 코딩] V12: 대상 계정은 서버가 토큰에서 판단한다 (username 미전송)
            body.put("current_password", current);
            body.put("new_password", newPass);
        } catch (JSONException e) {
            return;
        }

        changeBtn.setEnabled(false);
        ApiClient.post("/api/password", body, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                Toast.makeText(ChangePasswordActivity.this, R.string.msg_password_changed, Toast.LENGTH_SHORT).show();
                logoutAll();
            }

            @Override
            public void onFailure(String message) {
                changeBtn.setEnabled(true);
                Toast.makeText(ChangePasswordActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    // 저장된 로그인 정보(자동 로그인, 지문 로그인)를 모두 지우고 로그인 화면으로
    private void logoutAll() {
        new SessionManager(this).clear();
        new BioStore(this).clear();
        ApiClient.setToken(null);
        CurrentUser.clear();

        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }
}
