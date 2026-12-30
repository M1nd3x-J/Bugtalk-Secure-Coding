package com.android.bugtalk;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    private static final String[] SEARCH_TYPE_KEYS = {"title", "content", "title_content", "author"};

    private TextView searchType;
    private EditText inputSearch;
    private TextView emptyText;
    private PostAdapter adapter;

    private int selectedType = 0;

    private View eventBanner;
    private TextView eventTitle;
    private String eventUrl;

    // 알림 권한 요청 창. 허용하든 거절하든 따로 할 일은 없음
    private final ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> { });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        searchType = findViewById(R.id.search_type);
        inputSearch = findViewById(R.id.input_search);
        emptyText = findViewById(R.id.empty_text);
        RecyclerView postList = findViewById(R.id.post_list);

        adapter = new PostAdapter(post -> openPost(post));
        postList.setLayoutManager(new LinearLayoutManager(this));
        postList.setAdapter(adapter);

        String[] typeLabels = getResources().getStringArray(R.array.search_types);
        searchType.setText(typeLabels[selectedType]);
        searchType.setOnClickListener(v -> showSearchTypeMenu(typeLabels));

        inputSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard();
                loadPosts();
                return true;
            }
            return false;
        });

        findViewById(R.id.write_btn).setOnClickListener(v ->
                startActivity(new Intent(this, WriteActivity.class)));

        findViewById(R.id.profile_btn).setOnClickListener(v ->
                startActivity(new Intent(this, MyPageActivity.class)));

        eventBanner = findViewById(R.id.event_banner);
        eventTitle = findViewById(R.id.event_title);
        eventBanner.setOnClickListener(v -> openEvent());

        askNotificationPermission();
    }

    // Android 13 이상은 알림을 띄우려면 사용자에게 허락을 받아야 함
    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void openPost(Post post) {
        Intent intent = new Intent(this, PostDetailActivity.class);
        intent.putExtra("post_id", post.id);
        startActivity(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadPosts();
        loadEvents();
        GiftChecker.check(this);
    }

    // 진행 중인 이벤트가 있으면 첫 번째 이벤트를 배너로 보여 주기
    private void loadEvents() {
        ApiClient.get("/api/events", new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONArray events = response.optJSONArray("events");
                JSONObject first = (events != null) ? events.optJSONObject(0) : null;
                if (first == null) {
                    eventBanner.setVisibility(View.GONE);
                    return;
                }
                eventTitle.setText(first.optString("title"));
                eventUrl = ImageUtil.url(first.optString("url"));   // "/event/..." -> 전체 주소
                eventBanner.setVisibility(View.VISIBLE);
            }

            @Override
            public void onFailure(String message) {
                eventBanner.setVisibility(View.GONE);   // 배너는 실패해도 조용히 숨기기
            }
        });
    }

    private void openEvent() {
        Intent intent = new Intent(this, EventActivity.class);
        intent.putExtra("url", eventUrl);
        startActivity(intent);
    }

    private void showSearchTypeMenu(String[] typeLabels) {
        PopupMenu menu = new PopupMenu(this, searchType);

        for (int i=0;i<typeLabels.length;i++) {
            menu.getMenu().add(0, i, i, typeLabels[i]);
        }

        menu.setOnMenuItemClickListener(item -> {
            selectedType = item.getItemId();
            searchType.setText(typeLabels[selectedType]);

            if (!inputSearch.getText().toString().trim().isEmpty())
                loadPosts();

            return true;
        });
        menu.show();
    }

    private void loadPosts() {
        String keyword = inputSearch.getText().toString().trim();
        String path = "/api/posts?type=" + SEARCH_TYPE_KEYS[selectedType] + "&q=" + Uri.encode(keyword);

        ApiClient.get(path, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONArray array = response.optJSONArray("posts");
                List<Post> posts = new ArrayList<>();
                if (array != null) {
                    for (int i = 0; i < array.length(); i++) {
                        JSONObject item = array.optJSONObject(i);
                        if (item != null) {
                            posts.add(new Post(item));
                        }
                    }
                }
                if (keyword.isEmpty()) {
                    PostCache.savePosts(MainActivity.this, posts);   // 전체 목록일 때만 캐시에 저장
                }
                adapter.setPosts(posts);
                emptyText.setVisibility(posts.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onFailure(String message) {
                // 서버에 못 붙으면 저장된 글에서 찾아 보여 주기
                List<Post> cached = PostCache.search(MainActivity.this, SEARCH_TYPE_KEYS[selectedType], keyword);
                adapter.setPosts(cached);
                emptyText.setVisibility(cached.isEmpty() ? View.VISIBLE : View.GONE);
                Toast.makeText(MainActivity.this, R.string.msg_offline, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(inputSearch.getWindowToken(), 0);
        inputSearch.clearFocus();
    }
}