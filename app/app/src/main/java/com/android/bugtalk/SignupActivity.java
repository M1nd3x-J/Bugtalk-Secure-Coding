package com.android.bugtalk;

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

public class SignupActivity extends AppCompatActivity {
    private EditText inputId, inputPass, inputPassConfirm, inputNickname, inputEmail;
    private Button signUpBtn;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_signup);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        inputId = findViewById(R.id.input_id);
        inputPass = findViewById(R.id.input_pass);
        inputPassConfirm = findViewById(R.id.input_pass_confirm);
        inputNickname = findViewById(R.id.input_nickname);
        inputEmail = findViewById(R.id.input_email);

        findViewById(R.id.back_btn).setOnClickListener(v -> finish());

        signUpBtn = findViewById(R.id.sign_up_btn);
        signUpBtn.setOnClickListener(v -> attemptSignUp());
    }

    private void attemptSignUp() {
        String id = inputId.getText().toString().trim();
        String pass = inputPass.getText().toString();
        String passConfirm = inputPassConfirm.getText().toString();
        String nickname = inputNickname.getText().toString().trim();

        if (id.isEmpty() || pass.isEmpty() || nickname.isEmpty()) {
            Toast.makeText(this, R.string.msg_empty_signup, Toast.LENGTH_SHORT).show();
            return;
        }

        if (pass.length() < 8) {
            Toast.makeText(this, R.string.msg_password_short, Toast.LENGTH_SHORT).show();
            return;
        }

        if (!pass.equals(passConfirm)) {
            Toast.makeText(this, R.string.msg_password_mismatch, Toast.LENGTH_SHORT).show();
            return;
        }

        JSONObject body = new JSONObject();
        try {
            body.put("username", id);
            body.put("password", pass);
            body.put("nickname", nickname);
            body.put("email", inputEmail.getText().toString().trim());
        } catch (JSONException e) {
            return;
        }

        signUpBtn.setEnabled(false);
        ApiClient.post("/api/signup", body, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                Toast.makeText(SignupActivity.this, response.optString("message"), Toast.LENGTH_SHORT).show();
                finish();
            }

            @Override
            public void onFailure(String message) {
                signUpBtn.setEnabled(true);
                Toast.makeText(SignupActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }
}