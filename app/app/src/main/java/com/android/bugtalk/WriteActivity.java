package com.android.bugtalk;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

public class WriteActivity extends AppCompatActivity {
    private int postId;   // -1 이면 새 글, 아니면 수정할 글 번호

    private EditText inputTitle;
    private EditText inputContent;
    private CheckBox secret;
    private Button submitBtn;

    // 9단계: 이미지 첨부
    private MaterialButton attachBtn;
    private View attachPreview;
    private ImageView attachThumb;
    private TextView attachName;
    private TextView attachSize;

    private String imageUrl;    // 서버에 올린 이미지 주소 (첨부 없으면 null)
    private String imageName;   // 원래 파일 이름

    // Photo Picker: 권한 없이, 사용자가 고른 사진 1장만 앱에 전달돼요
    private final ActivityResultLauncher<PickVisualMediaRequest> pickImage =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {   // 고르지 않고 닫으면 null
                    uploadImage(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_write);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        inputTitle = findViewById(R.id.input_title);
        inputContent = findViewById(R.id.input_content);
        secret = findViewById(R.id.secret);
        submitBtn = findViewById(R.id.submit_btn);
        TextView writeTitle = findViewById(R.id.write_title);

        findViewById(R.id.close_btn).setOnClickListener(v -> finish());

        attachBtn = findViewById(R.id.attach_btn);
        attachPreview = findViewById(R.id.attach_preview);
        attachThumb = findViewById(R.id.attach_thumb);
        attachName = findViewById(R.id.attach_name);
        attachSize = findViewById(R.id.attach_size);

        attachBtn.setOnClickListener(v -> pickImage.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build()));

        findViewById(R.id.remove_attach_btn).setOnClickListener(v -> showAttachment(null, null, -1));

        submitBtn.setOnClickListener(v -> submit());

        // 수정 모드면 기존 내용 채우기
        postId = getIntent().getIntExtra("post_id", -1);
        if (postId != -1) {
            writeTitle.setText(R.string.edit_post);
            inputTitle.setText(getIntent().getStringExtra("title"));
            inputContent.setText(htmlToText(getIntent().getStringExtra("content")));
            secret.setChecked(getIntent().getBooleanExtra("is_secret", false));
            showAttachment(getIntent().getStringExtra("image_url"),
                    getIntent().getStringExtra("image_name"), -1);
        }
    }

    private void submit() {
        String title = inputTitle.getText().toString().trim();
        String content = inputContent.getText().toString();

        if (title.isEmpty()) {
            Toast.makeText(this, R.string.hint_title, Toast.LENGTH_SHORT).show();
            return;
        }

        JSONObject body = new JSONObject();
        try {
            body.put("title", title);
            body.put("content", textToHtml(content));
            body.put("is_secret", secret.isChecked());
            body.put("image_url", imageUrl != null ? imageUrl : JSONObject.NULL);
            body.put("image_name", imageName != null ? imageName : JSONObject.NULL);
        } catch (JSONException e) {
            return;
        }

        submitBtn.setEnabled(false);
        ApiClient.ApiCallback callback = new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                Toast.makeText(WriteActivity.this,
                        postId == -1 ? R.string.msg_posted : R.string.msg_edited,
                        Toast.LENGTH_SHORT).show();
                finish();   // 이전 화면으로 돌아가면 onResume 에서 새로고침
            }

            @Override
            public void onFailure(String message) {
                submitBtn.setEnabled(true);
                Toast.makeText(WriteActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        };

        if (postId == -1) {
            ApiClient.post("/api/posts", body, callback);
        } else {
            ApiClient.put("/api/posts/" + postId, body, callback);
        }
    }

    // 고른 사진을 서버에 올리고, 받은 주소를 첨부로 표시
    private void uploadImage(Uri uri) {
        byte[] data;
        try {
            data = ImageUtil.readBytes(this, uri);
        } catch (IOException e) {
            Toast.makeText(this, R.string.msg_read_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        String fileName = ImageUtil.getFileName(this, uri);
        String mimeType = getContentResolver().getType(uri);   // 예: image/jpeg

        setUploading(true);
        ApiClient.upload("/api/upload", data, fileName, mimeType, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                setUploading(false);
                showAttachment(response.optString("url"), response.optString("name"),
                        response.optLong("size"));
            }

            @Override
            public void onFailure(String message) {
                setUploading(false);
                Toast.makeText(WriteActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    // 올리는 동안에는 등록·첨부 버튼 잠그기
    private void setUploading(boolean uploading) {
        submitBtn.setEnabled(!uploading);
        attachBtn.setEnabled(!uploading);
        if (uploading) {
            Toast.makeText(this, R.string.msg_uploading, Toast.LENGTH_SHORT).show();
        }
    }

    // 첨부 줄 표시 (url 이 null 이면 첨부 없음, size 가 -1 이면 크기 모름)
    private void showAttachment(String url, String name, long size) {
        imageUrl = url;
        imageName = name;

        if (url == null) {
            attachPreview.setVisibility(View.GONE);
            attachBtn.setText(R.string.attach_image);
            return;
        }
        attachPreview.setVisibility(View.VISIBLE);
        attachBtn.setText(R.string.change_image);
        ImageUtil.load(attachThumb, url);
        attachName.setText(name);
        attachSize.setText(size >= 0 ? ImageUtil.formatSize(size) : "");
        attachSize.setVisibility(size >= 0 ? View.VISIBLE : View.GONE);
    }

    // 입력한 글을 본문 HTML 로: 줄마다 <p> 로 감싸기
    private static String textToHtml(String text) {
        StringBuilder html = new StringBuilder();
        for (String line : text.split("\n")) {
            html.append("<p>").append(line).append("</p>");
        }
        return html.toString();
    }

    // 수정할 때: 본문 HTML 을 다시 입력칸용 글자로
    private static String htmlToText(String html) {
        if (html == null) return "";
        return html.replace("</p><p>", "\n")
                .replace("<p>", "")
                .replace("</p>", "");
    }
}