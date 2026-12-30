package com.android.bugtalk;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class ApiClient {
    private static final String TAG = "ApiClient";
    public static final String BASE_URL = "http://127.0.0.1:5000";
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private static final OkHttpClient client = createClient();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    private static String token;

    public interface ApiCallback {
        void onSuccess(JSONObject response);
        void onFailure(String message);
    }

    // [시큐어] V11: 모든 인증서를 신뢰하던 trust-all/호스트명 무검증을 제거.
    // 기본 OkHttpClient는 시스템 신뢰 저장소로 인증서와 호스트명을 정상 검증한다.
    private static OkHttpClient createClient() {
        return new OkHttpClient.Builder().build();
    }

    // 12단계: AnalyticsTracker도 같은 client를 쓰도록
    public static OkHttpClient getClient() {
        return client;
    }

    public static void setToken(String newToken) {
        token = newToken;
    }

    public static void post(String path, JSONObject body, ApiCallback callback) {
        // [시큐어] V13: 요청 본문(비밀번호 등)을 로그로 남기지 않는다
        Request.Builder builder = new Request.Builder()
                .url(BASE_URL + path)
                .post(RequestBody.create(body.toString(), JSON));
        send(builder, callback);
    }

    public static void get(String path, ApiCallback callback) {
        send(new Request.Builder().url(BASE_URL + path).get(), callback);
    }

    private static void send(Request.Builder builder, ApiCallback callback) {
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        Request request = builder.build();
        // [시큐어] V13: 토큰을 로그로 남기지 않는다
        Log.d(TAG, "--> " + request.method() + " " + request.url());

        // enqueue: 백그라운드 스레드에서 요청하고, 끝나면 아래 콜백을 호출
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                Log.e(TAG, "network error", e);
                mainHandler.post(() -> callback.onFailure("서버에 연결할 수 없습니다"));
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                String text = response.body() != null ? response.body().string() : "";
                // [시큐어] V13: 응답 본문(PII 등)을 로그로 남기지 않는다
                Log.d(TAG, "<-- " + response.code());
                try {
                    JSONObject json = new JSONObject(text);
                    if (response.isSuccessful()) {  // 상태코드 200번대
                        mainHandler.post(() -> callback.onSuccess(json));
                    } else {    // 400번대 등
                        String message = json.optString("message", "요청에 실패했습니다");
                        mainHandler.post(() -> callback.onFailure(message));
                    }
                } catch (JSONException e) {
                    mainHandler.post(() -> callback.onFailure("응답을 해석할 수 없습니다"));
                }
            }
        });
    }

    public static String getToken() {
        return token;
    }

    public static void put(String path, JSONObject body, ApiCallback callback) {
        Request.Builder builder = new Request.Builder()
                .url(BASE_URL + path)
                .put(RequestBody.create(body.toString(), JSON));
        send(builder, callback);
    }

    public static void delete(String path, ApiCallback callback) {
        send(new Request.Builder().url(BASE_URL + path).delete(), callback);
    }

    // 9단계: 파일 올리기 (multipart/form-data)
    public static void upload(String path, byte[] data, String fileName, String mimeType, ApiCallback callback) {
        MediaType type = MediaType.parse(mimeType != null ? mimeType : "application/octet-stream");
        MultipartBody body = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("file", fileName, RequestBody.create(data, type))
                .build();
        send(new Request.Builder().url(BASE_URL + path).post(body), callback);
    }

    // 9단계: 파일(바이트) 받기
    public interface BytesCallback {
        void onSuccess(byte[] data);
        void onFailure(String message);
    }

    public static void download(String url, BytesCallback callback) {
        Request request = new Request.Builder().url(url).get().build();
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                mainHandler.post(() -> callback.onFailure("서버에 연결할 수 없습니다"));
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                if (!response.isSuccessful() || response.body() == null) {
                    mainHandler.post(() -> callback.onFailure("파일을 받지 못했어요"));
                    return;
                }
                byte[] data = response.body().bytes();
                mainHandler.post(() -> callback.onSuccess(data));
            }
        });
    }
}
