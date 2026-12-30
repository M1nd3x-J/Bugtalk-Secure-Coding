package com.android.bugtalk;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import androidx.biometric.BiometricPrompt;
import java.nio.charset.StandardCharsets;
import javax.crypto.Cipher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.ImageViewCompat;

import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.android.material.materialswitch.MaterialSwitch;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.Locale;

public class MyPageActivity extends AppCompatActivity {
    private TextView myNickname;
    private TextView myId;
    private TextView myPoints;
    private TextView myEmail;
    private TextView myPhone;
    private LinearLayout logList;
    private TextView emptyLog;
    private ShapeableImageView profileImage;
    private MaterialSwitch bioLogin;
    private BioStore bioStore;

    // 9단계: 프로필 사진 고르기 (Photo Picker)
    private final ActivityResultLauncher<PickVisualMediaRequest> pickImage =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
                    uploadProfile(uri);
                }
            });

    private static final int RECENT_COUNT = 3;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        // [시큐어] V20: 민감 화면 캡처·녹화·최근앱 미리보기 차단
        getWindow().setFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE,
                android.view.WindowManager.LayoutParams.FLAG_SECURE);
        setContentView(R.layout.activity_my_page);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        myNickname = findViewById(R.id.my_nickname);
        myId = findViewById(R.id.my_id);
        myPoints = findViewById(R.id.my_points);
        myEmail = findViewById(R.id.my_email);
        myPhone = findViewById(R.id.my_phone);
        logList = findViewById(R.id.log_list);
        emptyLog = findViewById(R.id.empty_log);
        profileImage = findViewById(R.id.profile_image);

        bioStore = new BioStore(this);
        bioLogin = findViewById(R.id.bio_login);
        bioLogin.setChecked(bioStore.isEnabledFor(CurrentUser.username));
        bioLogin.setOnClickListener(v -> onBioClick());

        findViewById(R.id.photo_btn).setOnClickListener(v -> showPhotoSheet());

        findViewById(R.id.back_btn).setOnClickListener(v -> finish());

        findViewById(R.id.gift_btn).setOnClickListener(v ->
                startActivity(new Intent(this, GiftActivity.class)));

        findViewById(R.id.view_all).setOnClickListener(v ->
                startActivity(new Intent(this, PointHistoryActivity.class)));

        findViewById(R.id.copy_btn).setOnClickListener(v -> copyPhone());

        findViewById(R.id.password_btn).setOnClickListener(v ->
                startActivity(new Intent(this, ChangePasswordActivity.class)));

        findViewById(R.id.logout_btn).setOnClickListener(v -> logout());
    }

    // 선물하고 돌아왔을 때 잔액·내역이 바로 바뀌도록 onResume 에서 불러오기
    @Override
    protected void onResume() {
        super.onResume();
        loadMe();
        loadPoints();
    }

    private void loadMe() {
        ApiClient.get("/api/me", new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONObject user = response.optJSONObject("user");
                if (user == null)
                    return;

                myNickname.setText(user.optString("nickname"));
                myId.setText(user.optString("username"));
                myEmail.setText(textOrDash(user, "email"));
                myPhone.setText(textOrDash(user, "phone"));
                showProfile(user.isNull("profile_image") ? null : user.optString("profile_image"));
            }

            @Override
            public void onFailure(String message) {
                Toast.makeText(MyPageActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadPoints() {
        ApiClient.get("/api/points", new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                myPoints.setText(formatNumber(response.optInt("points")));
                showLogs(response.optJSONArray("logs"));
            }

            @Override
            public void onFailure(String message) {
                Toast.makeText(MyPageActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    // 내역을 한 줄씩 item_point_log 로 만들어 log_list 에 붙이기
    private void showLogs(JSONArray logs) {
        logList.removeAllViews();

        int total = (logs == null) ? 0 : logs.length();
        int count = Math.min(total, RECENT_COUNT);
        emptyLog.setVisibility(total == 0 ? View.VISIBLE : View.GONE);

        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < count; i++) {
            JSONObject log = logs.optJSONObject(i);
            if (log == null)
                continue;

            View row = inflater.inflate(R.layout.item_point_log, logList, false);
            TextView logText = row.findViewById(R.id.log_text);
            TextView logTime = row.findViewById(R.id.log_time);
            TextView logAmount = row.findViewById(R.id.log_amount);

            boolean sent = log.optString("from_user").equals(CurrentUser.username);
            String amount = formatNumber(log.optInt("amount"));

            if (sent) {
                logText.setText(getString(R.string.log_sent, log.optString("to_nickname")));
                logAmount.setText(getString(R.string.amount_minus, amount));
                logAmount.setTextColor(ContextCompat.getColor(this, R.color.red));
            } else {
                logText.setText(getString(R.string.log_received, log.optString("from_nickname")));
                logAmount.setText(getString(R.string.amount_plus, amount));
                logAmount.setTextColor(ContextCompat.getColor(this, R.color.blue));
            }
            logTime.setText(TimeUtil.formatDateTime(log.optLong("created_at")));

            logList.addView(row);
        }
    }

    // 하단 시트: 앨범에서 선택 / 기본 이미지로 변경
    private void showPhotoSheet() {
        BottomSheetDialog sheet = new BottomSheetDialog(this, R.style.BtBottomSheetDialog);
        View view = getLayoutInflater().inflate(R.layout.sheet_profile_photo, null);

        view.findViewById(R.id.pick_photo_btn).setOnClickListener(v -> {
            sheet.dismiss();
            pickImage.launch(new PickVisualMediaRequest.Builder()
                    .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                    .build());
        });
        view.findViewById(R.id.reset_photo_btn).setOnClickListener(v -> {
            sheet.dismiss();
            saveProfileImage(null);
        });

        sheet.setContentView(view);
        sheet.show();
    }

    // ① 사진을 올려 주소를 받고 → ② 그 주소를 내 프로필로 저장
    private void uploadProfile(Uri uri) {
        byte[] data;
        try {
            data = ImageUtil.readBytes(this, uri);
        } catch (IOException e) {
            Toast.makeText(this, R.string.msg_read_failed, Toast.LENGTH_SHORT).show();
            return;
        }

        ApiClient.upload("/api/upload", data, ImageUtil.getFileName(this, uri),
                getContentResolver().getType(uri), new ApiClient.ApiCallback() {
                    @Override
                    public void onSuccess(JSONObject response) {
                        saveProfileImage(response.optString("url"));
                    }

                    @Override
                    public void onFailure(String message) {
                        Toast.makeText(MyPageActivity.this, message, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    // 서버에 내 프로필 사진 주소 저장 (null 이면 기본 이미지)
    private void saveProfileImage(String url) {
        JSONObject body = new JSONObject();
        try {
            body.put("image_url", url != null ? url : JSONObject.NULL);
        } catch (JSONException e) {
            return;
        }

        ApiClient.put("/api/me/profile-image", body, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                showProfile(url);
                Toast.makeText(MyPageActivity.this, R.string.msg_photo_changed, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onFailure(String message) {
                Toast.makeText(MyPageActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    // 사진이 있으면 원 안에 꽉 차게, 없으면 기본 사람 아이콘
    private void showProfile(String path) {
        if (path == null) {
            Glide.with(this).clear(profileImage);
            int padding = Math.round(12 * getResources().getDisplayMetrics().density);  // 12dp -> px
            profileImage.setPadding(padding, padding, padding, padding);
            ImageViewCompat.setImageTintList(profileImage,
                    ContextCompat.getColorStateList(this, R.color.gray_400));
            profileImage.setImageResource(R.drawable.ic_person);
        } else {
            profileImage.setPadding(0, 0, 0, 0);
            ImageViewCompat.setImageTintList(profileImage, null);   // 사진에 회색 틴트가 덮이지 않게
            ImageUtil.load(profileImage, path);
        }
    }

    // 스위치를 누르면 켜짐/꺼짐이 이미 바뀐 상태로 들어옴
    private void onBioClick() {
        if (!bioLogin.isChecked()) {
            bioStore.clear();
            BioCrypto.deleteKey();
            Toast.makeText(this, R.string.msg_bio_off, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!BioHelper.canUse(this)) {
            bioLogin.setChecked(false);
            Toast.makeText(this, R.string.msg_bio_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        if (CurrentUser.username == null) {
            bioLogin.setChecked(false);
            Toast.makeText(this, R.string.msg_bio_need_login, Toast.LENGTH_SHORT).show();
            return;
        }

        enableBioLogin();
    }

    // [시큐어 코딩] V07/V24: 서버에서 refresh token 을 받아, 생체인증 전용 키로 암호화해 저장
    private void enableBioLogin() {
        ApiClient.post("/api/refresh-token", new JSONObject(), new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                final String token = response.optString("refresh_token");
                final Cipher cipher;
                try {
                    cipher = BioCrypto.getEncryptCipher();
                } catch (Exception e) {
                    bioLogin.setChecked(false);
                    Toast.makeText(MyPageActivity.this, R.string.msg_bio_unavailable, Toast.LENGTH_SHORT).show();
                    return;
                }
                BioHelper.showForCrypto(MyPageActivity.this, getString(R.string.bio_setup_title),
                        getString(R.string.bio_setup_subtitle), getString(R.string.bio_cancel), cipher,
                        new BioHelper.CryptoCallback() {
                            @Override
                            public void onSuccess(BiometricPrompt.CryptoObject crypto) {
                                try {
                                    Cipher c = crypto.getCipher();
                                    byte[] ct = c.doFinal(token.getBytes(StandardCharsets.UTF_8));
                                    String ivB64 = Base64.encodeToString(c.getIV(), Base64.NO_WRAP);
                                    String ctB64 = Base64.encodeToString(ct, Base64.NO_WRAP);
                                    bioStore.enable(CurrentUser.username, ivB64, ctB64);
                                    Toast.makeText(MyPageActivity.this, R.string.msg_bio_on, Toast.LENGTH_SHORT).show();
                                } catch (Exception e) {
                                    bioLogin.setChecked(false);
                                    Toast.makeText(MyPageActivity.this, R.string.msg_bio_unavailable, Toast.LENGTH_SHORT).show();
                                }
                            }

                            @Override
                            public void onFail() {
                                bioLogin.setChecked(false);
                            }
                        });
            }

            @Override
            public void onFailure(String message) {
                bioLogin.setChecked(false);
                Toast.makeText(MyPageActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void copyPhone() {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        ClipData clip = ClipData.newPlainText("phone", myPhone.getText());
        // [시큐어] V31: 민감 정보로 표시 — 클립보드 미리보기·히스토리 노출 최소화 (API 33+)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            android.os.PersistableBundle extras = new android.os.PersistableBundle();
            extras.putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true);
            clip.getDescription().setExtras(extras);
        }
        clipboard.setPrimaryClip(clip);
        Toast.makeText(this, R.string.msg_copied, Toast.LENGTH_SHORT).show();
    }

    private void logout() {
        new SessionManager(this).clear();
        ApiClient.setToken(null);
        CurrentUser.clear();

        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    // 값이 없으면(null) "-" 표시
    private static String textOrDash(JSONObject json, String key) {
        return json.isNull(key) ? "-" : json.optString(key);
    }

    // 5000 -> "5,000"
    private static String formatNumber(int number) {
        return String.format(Locale.KOREA, "%,d", number);
    }
}