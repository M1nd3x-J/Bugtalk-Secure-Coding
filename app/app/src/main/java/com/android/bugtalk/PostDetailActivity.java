package com.android.bugtalk;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.imageview.ShapeableImageView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import android.content.ContentValues;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import androidx.core.content.FileProvider;

import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

public class PostDetailActivity extends AppCompatActivity {
    private int postId;

    private TextView postTitle;
    private TextView postAuthor;
    private TextView postMeta;
    private ShapeableImageView authorImage;
    private ShapeableImageView postImage;
    private WebView postContent;
    private TextView secretText;
    private View commentSection;
    private View commentBar;
    private TextView commentTotal;
    private EditText inputComment;
    private Button commentBtn;
    private CommentAdapter commentAdapter;
    private ImageButton moreBtn;
    private JSONObject currentPost;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_post_detail);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        postId = getIntent().getIntExtra("post_id", -1);
        AnalyticsTracker.track(this, "post_view");   // 12단계

        postTitle = findViewById(R.id.post_title);
        postAuthor = findViewById(R.id.post_author);
        postMeta = findViewById(R.id.post_meta);
        authorImage = findViewById(R.id.author_image);

        postImage = findViewById(R.id.post_image);
        postImage.setOnLongClickListener(v -> {
            showImageMenu();
            return true;   // true: 길게 누르기를 여기서 처리했다는 뜻
        });

        postContent = findViewById(R.id.post_content);
        secretText = findViewById(R.id.secret_text);
        commentSection = findViewById(R.id.comment_section);
        commentBar = findViewById(R.id.comment_bar);
        commentTotal = findViewById(R.id.comment_total);
        inputComment = findViewById(R.id.input_comment);
        commentBtn = findViewById(R.id.comment_btn);

        findViewById(R.id.back_btn).setOnClickListener(v -> finish());

        setupWebView();

        commentAdapter = new CommentAdapter();
        RecyclerView commentList = findViewById(R.id.comment_list);
        commentList.setLayoutManager(new LinearLayoutManager(this));
        commentList.setAdapter(commentAdapter);

        commentBtn.setOnClickListener(v -> sendComment());

        moreBtn = findViewById(R.id.more_btn);
        moreBtn.setOnClickListener(v -> showMoreMenu());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadPost();
    }

    private void setupWebView() {
        // [시큐어] 본문은 표시 전용 — 자바스크립트와 앱 브리지를 모두 끈다(저장형 XSS 차단)
        WebSettings settings = postContent.getSettings();
        settings.setJavaScriptEnabled(false);
    }

    private void loadPost() {
        ApiClient.get("/api/posts/" + postId, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONObject post = response.optJSONObject("post");
                if (post != null) {
                    showPost(post);
                    PostCache.saveContent(PostDetailActivity.this, postId, post.optString("content"));
                }
            }

            @Override
            public void onFailure(String message) {
                Toast.makeText(PostDetailActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showPost(JSONObject post) {
        currentPost = post;
        boolean isMine = post.optString("author_username").equals(CurrentUser.username)
                || CurrentUser.isAdmin();
        moreBtn.setVisibility(isMine ? View.VISIBLE : View.GONE);

        postTitle.setText(post.optString("title"));
        postAuthor.setText(post.optString("author"));
        postMeta.setText(getString(R.string.detail_meta,
                TimeUtil.format(this, post.optLong("created_at")), post.optInt("view_count")));
        String authorImagePath = post.isNull("author_image") ? null : post.optString("author_image");
        authorImage.setVisibility(authorImagePath != null ? View.VISIBLE : View.GONE);
        ImageUtil.load(authorImage, authorImagePath);

        // 비밀글은 작성자와 운영자만 볼 수 있음
        boolean secret = post.optInt("is_secret") == 1;
        boolean canRead = !secret
                || post.optString("author_username").equals(CurrentUser.username)
                || CurrentUser.isAdmin();

        // 첨부 이미지
        String imagePath = post.isNull("image_url") ? null : post.optString("image_url");
        postImage.setVisibility(canRead && imagePath != null ? View.VISIBLE : View.GONE);
        ImageUtil.load(postImage, canRead ? imagePath : null);

        if (canRead) {
            showContent(post.optString("content"));
            postContent.setVisibility(View.VISIBLE);
            secretText.setVisibility(View.GONE);
            commentSection.setVisibility(View.VISIBLE);
            commentBar.setVisibility(View.VISIBLE);
        } else {
            postContent.setVisibility(View.GONE);
            secretText.setVisibility(View.VISIBLE);
            commentSection.setVisibility(View.GONE);
            commentBar.setVisibility(View.GONE);
        }

        JSONArray array = post.optJSONArray("comments");
        List<Comment> comments = new ArrayList<>();
        if (array != null) {
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.optJSONObject(i);
                if (item != null) {
                    comments.add(new Comment(item));
                }
            }
        }
        commentAdapter.setComments(comments);
        commentTotal.setText(String.valueOf(comments.size()));
    }

    // 서버가 준 HTML 본문을 글자 크기, 여백 스타일과 함께 WebView에 표시
    private void showContent(String html) {
        String page = "<html><head>"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                + "<style>"
                + "body{margin:0;padding:20px;font-size:15px;line-height:1.7;color:#1F2328;word-break:break-all}"
                + "p{margin:0 0 12px}img{max-width:100%;border-radius:8px}"
                + "</style></head><body>"
                + html
                + "</body></html>";
        postContent.loadDataWithBaseURL(ApiClient.BASE_URL, page, "text/html", "utf-8", null);
    }

    private void sendComment() {
        String content = inputComment.getText().toString().trim();
        if (content.isEmpty()) {
            Toast.makeText(this, R.string.hint_comment, Toast.LENGTH_SHORT).show();
            return;
        }

        JSONObject body = new JSONObject();
        try {
            body.put("content", content);
        } catch (JSONException e) {
            return;
        }

        commentBtn.setEnabled(false);
        ApiClient.post("/api/posts/" + postId + "/comments", body, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                commentBtn.setEnabled(true);
                inputComment.setText("");
                hideKeyboard();
                loadPost();   // 새 댓글이 보이게 다시 불러오기
            }

            @Override
            public void onFailure(String message) {
                commentBtn.setEnabled(true);
                Toast.makeText(PostDetailActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(inputComment.getWindowToken(), 0);
        inputComment.clearFocus();
    }

    private void showMoreMenu() {
        PopupMenu menu = new PopupMenu(this, moreBtn);
        menu.getMenu().add(0, 0, 0, R.string.menu_edit);
        menu.getMenu().add(0, 1, 1, R.string.menu_delete);
        menu.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 0) {
                openEdit();
            } else {
                confirmDelete();
            }
            return true;
        });
        menu.show();
    }

    private void openEdit() {
        if (currentPost == null) return;
        Intent intent = new Intent(this, WriteActivity.class);
        intent.putExtra("post_id", postId);
        intent.putExtra("title", currentPost.optString("title"));
        intent.putExtra("content", currentPost.optString("content"));
        intent.putExtra("is_secret", currentPost.optInt("is_secret") == 1);
        intent.putExtra("image_url", currentPost.isNull("image_url") ? null : currentPost.optString("image_url"));
        intent.putExtra("image_name", currentPost.optString("image_name"));
        startActivity(intent);
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(this)
                .setMessage(R.string.confirm_delete)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.menu_delete, (dialog, which) -> deletePost())
                .show();
    }

    private void deletePost() {
        ApiClient.delete("/api/posts/" + postId, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                Toast.makeText(PostDetailActivity.this, R.string.msg_deleted, Toast.LENGTH_SHORT).show();
                finish();
            }

            @Override
            public void onFailure(String message) {
                Toast.makeText(PostDetailActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    // 하단 시트: 기기에 저장 / 공유하기
    private void showImageMenu() {
        if (currentPost == null || currentPost.isNull("image_url")) return;

        BottomSheetDialog sheet = new BottomSheetDialog(this, R.style.BtBottomSheetDialog);
        View view = getLayoutInflater().inflate(R.layout.sheet_image_menu, null);

        view.findViewById(R.id.save_image_btn).setOnClickListener(v -> {
            sheet.dismiss();
            downloadImage(true);
        });
        view.findViewById(R.id.share_image_btn).setOnClickListener(v -> {
            sheet.dismiss();
            downloadImage(false);
        });

        sheet.setContentView(view);
        sheet.show();
    }

    // 서버에서 이미지를 받아서 저장(save=true) 또는 공유
    private void downloadImage(boolean save) {
        String url = ImageUtil.url(currentPost.optString("image_url"));
        String fileName = currentPost.optString("image_name", "image.png");   // 글쓴이가 올린 원래 파일 이름

        ApiClient.download(url, new ApiClient.BytesCallback() {
            @Override
            public void onSuccess(byte[] data) {
                if (save) {
                    saveToDownloads(data, fileName);
                } else {
                    shareImage(data, fileName);
                }
            }

            @Override
            public void onFailure(String message) {
                Toast.makeText(PostDetailActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    // [시큐어] V17: 공용 저장소 대신 앱 전용 외부 저장소(Pictures/BugTalk)에 저장 — 다른 앱이 읽지 못함
    private void saveToDownloads(byte[] data, String fileName) {
        String safe = safeName(fileName);
        File dir = new File(getExternalFilesDir(Environment.DIRECTORY_PICTURES), "BugTalk");
        if (!dir.exists()) dir.mkdirs();
        File file = new File(dir, safe);
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(data);
            Toast.makeText(this, R.string.msg_saved, Toast.LENGTH_SHORT).show();
        } catch (IOException e) {
            Toast.makeText(this, R.string.msg_save_failed, Toast.LENGTH_SHORT).show();
        }
    }

    // [시큐어] V21: 파일 이름에서 경로 요소를 제거해 경로 조작을 막는다
    private String safeName(String name) {
        if (name == null || name.isEmpty()) return "image.png";
        String base = new File(name).getName();            // 디렉터리 부분 제거
        base = base.replaceAll("[^A-Za-z0-9._-]", "_");    // 허용 문자만
        if (base.isEmpty() || base.equals(".") || base.equals("..")) return "image.png";
        return base;
    }

    // 앱 cache 폴더에 임시 파일로 쓰고, FileProvider Uri 로 다른 앱에 공유
    private void shareImage(byte[] data, String fileName) {
        File dir = new File(getCacheDir(), "shared");
        File file = new File(dir, safeName(fileName));   // [시큐어] V21: 파일명 정규화
        try {
            File parent = file.getParentFile();
            if (parent != null) parent.mkdirs();   // 폴더가 없으면 만들기
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(data);
            }
        } catch (IOException e) {
            Toast.makeText(this, R.string.msg_save_failed, Toast.LENGTH_SHORT).show();
            return;
        }

        Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);

        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("image/*");
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);   // 받는 앱에게 이 파일 읽기 권한
        startActivity(Intent.createChooser(intent, getString(R.string.share)));
    }
}