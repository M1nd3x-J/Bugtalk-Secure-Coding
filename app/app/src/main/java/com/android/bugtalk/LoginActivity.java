package com.android.bugtalk;

import android.content.Intent;
import android.os.Bundle;
import android.util.Base64;
import androidx.biometric.BiometricPrompt;
import java.nio.charset.StandardCharsets;
import javax.crypto.Cipher;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONException;
import org.json.JSONObject;

public class LoginActivity extends AppCompatActivity {
    private EditText inputId;
    private EditText inputPass;
    private CheckBox autoLogin;
    private Button loginBtn;

    private SessionManager session;
    private BioStore bioStore;
    private int versionTapCount = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        inputId = findViewById(R.id.input_id);
        inputPass = findViewById(R.id.input_pass);
        autoLogin = findViewById(R.id.auto_login);
        loginBtn = findViewById(R.id.login_btn);
        TextView signUp = findViewById(R.id.sign_up);

        loginBtn.setOnClickListener(v -> attemptLogin());

        signUp.setOnClickListener(v -> {
            Intent intent = new Intent(this, SignupActivity.class);
            startActivity(intent);
        });

        findViewById(R.id.version).setOnClickListener(v -> onVersionTap());

        session = new SessionManager(this);

        bioStore = new BioStore(this);
        View bioLoginBtn = findViewById(R.id.bio_login_btn);
        if (bioStore.isEnabled() && BioHelper.canUse(this)) {
            bioLoginBtn.setVisibility(View.VISIBLE);
            bioLoginBtn.setOnClickListener(v -> loginWithBio());
        }

        int securityResult = SecurityCheck.check(this);
        if (securityResult != SecurityCheck.OK) {
            showSecurityAlert(securityResult);
            return;
        }

        if (session.isAutoLogin()) {
            String savedId = session.getUserId();
            String refreshToken = session.getRefreshToken();

            if (savedId != null && refreshToken != null) {
                refreshLogin(savedId, refreshToken);
            }
        }
    }

    private void showSecurityAlert(int result) {
        int message;
        if (result == SecurityCheck.ROOTED) {
            message = R.string.msg_rooted;
        } else if (result == SecurityCheck.EMULATOR) {
            message = R.string.msg_emulator;
        } else {
            message = R.string.msg_tampered;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.security_alert_title)
                .setMessage(message)
                .setCancelable(false)
                .setPositiveButton(R.string.btn_exit, (dialog, which) -> finishAffinity())
                .show();
    }

    private void onVersionTap() {
        if (!BuildConfig.DEBUG) return;
        versionTapCount++;
        if (versionTapCount >= 7) {
            versionTapCount = 0;
            Toast.makeText(this, R.string.msg_dev_menu, Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, DebugActivity.class));
        }
    }

    private void loginWithBio() {
        byte[] iv = bioStore.getIv();
        final String id = bioStore.getUserId();
        final String ct = bioStore.getCipherText();
        if (iv == null || id == null || ct == null) {
            return;
        }
        final Cipher cipher;
        try {
            cipher = BioCrypto.getDecryptCipher(iv);
        } catch (Exception e) {
            bioStore.clear();
            BioCrypto.deleteKey();
            inputPass.requestFocus();
            return;
        }
        BioHelper.showForCrypto(this, getString(R.string.bio_login_title),
                getString(R.string.bio_login_subtitle), getString(R.string.bio_enter_password), cipher,
                new BioHelper.CryptoCallback() {
                    @Override
                    public void onSuccess(BiometricPrompt.CryptoObject crypto) {
                        try {
                            byte[] tokenBytes = crypto.getCipher().doFinal(Base64.decode(ct, Base64.NO_WRAP));
                            String token = new String(tokenBytes, StandardCharsets.UTF_8);
                            refreshLogin(id, token);
                        } catch (Exception e) {
                            inputPass.requestFocus();
                        }
                    }

                    @Override
                    public void onFail() {
                        inputPass.requestFocus();
                    }
                });
    }

    private void refreshLogin(String id, String refreshToken) {
        JSONObject body = new JSONObject();
        try {
            body.put("refresh_token", refreshToken);
        } catch (JSONException e) {
            return;
        }

        ApiClient.post("/api/refresh", body, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                ApiClient.setToken(response.optString("token"));

                JSONObject user = response.optJSONObject("user");
                CurrentUser.set(user);
                AnalyticsTracker.track(LoginActivity.this, "login");

                String nickname = (user != null) ? user.optString("nickname") : id;

                Intent intent = new Intent(LoginActivity.this, MainActivity.class);
                intent.putExtra("nickname", nickname);
                startActivity(intent);
                finish();
            }

            @Override
            public void onFailure(String message) {
                session.clear();
                inputId.setText(id);
            }
        });
    }

    private void attemptLogin() {
        String id = inputId.getText().toString().trim();
        String pass = inputPass.getText().toString();

        if (id.isEmpty() || pass.isEmpty()) {
            Toast.makeText(this, R.string.msg_empty_login, Toast.LENGTH_SHORT).show();
            return;
        }

        JSONObject body = new JSONObject();
        try {
            body.put("username", id);
            body.put("password", pass);
        } catch (JSONException e) {
            return;
        }

        loginBtn.setEnabled(false);

        ApiClient.post("/api/login", body, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                loginBtn.setEnabled(true);
                ApiClient.setToken(response.optString("token"));

                if (autoLogin.isChecked()) {
                    session.saveLogin(id, response.optString("refresh_token"));
                } else {
                    session.clear();
                }

                JSONObject user = response.optJSONObject("user");
                CurrentUser.set(user);
                AnalyticsTracker.track(LoginActivity.this, "login");

                String nickname = (user != null) ? user.optString("nickname") : id;

                Intent intent = new Intent(LoginActivity.this, MainActivity.class);
                intent.putExtra("nickname", nickname);
                startActivity(intent);
                finish();
            }

            @Override
            public void onFailure(String message) {
                loginBtn.setEnabled(true);
                Toast.makeText(LoginActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
