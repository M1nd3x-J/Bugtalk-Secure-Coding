package com.android.bugtalk;

import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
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

import java.util.Locale;

public class GiftActivity extends AppCompatActivity {
    private static final String TAG = "Gift";
    private static final int MAX_AMOUNT = 10000;

    private TextView myPoints;
    private EditText inputReceiver;
    private EditText inputAmount;
    private EditText inputMemo;
    private Button sendBtn;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_gift);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        myPoints = findViewById(R.id.my_points);
        inputReceiver = findViewById(R.id.input_receiver);
        inputAmount = findViewById(R.id.input_amount);
        inputMemo = findViewById(R.id.input_memo);
        sendBtn = findViewById(R.id.send_btn);

        findViewById(R.id.back_btn).setOnClickListener(v -> finish());

        sendBtn.setOnClickListener(v -> checkAndConfirm());

        loadPoints();
    }

    private void loadPoints() {
        ApiClient.get("/api/points", new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                myPoints.setText(String.format(Locale.KOREA, "%,d P", response.optInt("points")));
            }

            @Override
            public void onFailure(String message) {
                Toast.makeText(GiftActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    // 입력값 확인 후 확인 창 띄우기
    private void checkAndConfirm() {
        String to = inputReceiver.getText().toString().trim();
        String amountText = inputAmount.getText().toString().trim();

        if (to.isEmpty() || amountText.isEmpty()) {
            Toast.makeText(this, R.string.msg_gift_empty, Toast.LENGTH_SHORT).show();
            return;
        }

        int amount;

        try {
            amount = Integer.parseInt(amountText);
        } catch (NumberFormatException e) {
            Toast.makeText(this, R.string.msg_gift_amount, Toast.LENGTH_SHORT).show();
            return;
        }
        if (amount <= 0) {
            Toast.makeText(this, R.string.msg_gift_amount, Toast.LENGTH_SHORT).show();
            return;
        }

        // [취약점 심기] 한도 검사를 앱에서만
        if (amount > MAX_AMOUNT) {
            Toast.makeText(this, R.string.msg_gift_limit, Toast.LENGTH_SHORT).show();
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.confirm_gift_title)
                .setMessage(getString(R.string.confirm_gift_msg, to,
                        String.format(Locale.KOREA, "%,d", amount)))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.btn_send_gift, (dialog, which) -> sendGift(to, amount))
                .show();
    }

    private void sendGift(String to, int amount) {
        JSONObject body = new JSONObject();
        try {
            // [시큐어] V10: 보내는 사람은 서버가 토큰으로 결정 (from 미전송)
            body.put("to", to);
            body.put("amount", amount);
            body.put("memo", inputMemo.getText().toString().trim());
        } catch (JSONException e) {
            return;
        }


        sendBtn.setEnabled(false);

        ApiClient.post("/api/points/send", body, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                AnalyticsTracker.track(GiftActivity.this, "gift_send");   // 12단계
                Toast.makeText(GiftActivity.this, response.optString("message"), Toast.LENGTH_SHORT).show();
                finish();   // 내 정보로 돌아가면 onResume 에서 잔액·내역 새로고침
            }

            @Override
            public void onFailure(String message) {
                sendBtn.setEnabled(true);
                Toast.makeText(GiftActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }
}