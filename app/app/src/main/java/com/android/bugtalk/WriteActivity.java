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
    private int postId;

    private EditText inputTitle;
    private EditText inputContent;
    private CheckBox secret;
    private Button submitBtn;

    private MaterialButton attachBtn;
    private View attachPreview;
    private ImageView attachThumb;
    private TextView attachName;
    private TextView attachSize;

    private String imageUrl;
    private String imageName;

    private final ActivityResultLauncher<PickVisualMediaRequest> pickImage =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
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
                finish();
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

    private void uploadImage(Uri uri) {
        byte[] data;
        try {
            data = ImageUtil.readBytes(this, uri);
        } catch (IOException e) {
            Toast.makeText(this, R.string.msg_read_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        String fileName = ImageUtil.getFileName(this, uri);
        String mimeType = getContentResolver().getType(uri);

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

    private void setUploading(boolean uploading) {
        submitBtn.setEnabled(!uploading);
        attachBtn.setEnabled(!uploading);
        if (uploading) {
            Toast.makeText(this, R.string.msg_uploading, Toast.LENGTH_SHORT).show();
        }
    }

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

    private static String textToHtml(String text) {
        StringBuilder html = new StringBuilder();
        for (String line : text.split("\n")) {
            html.append("<p>").append(line).append("</p>");
        }
        return html.toString();
    }

    private static String htmlToText(String html) {
        if (html == null) return "";
        return html.replace("</p><p>", "\n")
                .replace("<p>", "")
                .replace("</p>", "");
    }
}