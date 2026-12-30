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

    private static OkHttpClient createClient() {
        return new OkHttpClient.Builder().build();
    }

    public static OkHttpClient getClient() {
        return client;
    }

    public static void setToken(String newToken) {
        token = newToken;
    }

    public static void post(String path, JSONObject body, ApiCallback callback) {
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
        Log.d(TAG, "--> " + request.method() + " " + request.url());

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                Log.e(TAG, "network error", e);
                mainHandler.post(() -> callback.onFailure("서버에 연결할 수 없습니다"));
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                String text = response.body() != null ? response.body().string() : "";
                Log.d(TAG, "<-- " + response.code());
                try {
                    JSONObject json = new JSONObject(text);
                    if (response.isSuccessful()) {
                        mainHandler.post(() -> callback.onSuccess(json));
                    } else {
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

    public static void upload(String path, byte[] data, String fileName, String mimeType, ApiCallback callback) {
        MediaType type = MediaType.parse(mimeType != null ? mimeType : "application/octet-stream");
        MultipartBody body = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("file", fileName, RequestBody.create(data, type))
                .build();
        send(new Request.Builder().url(BASE_URL + path).post(body), callback);
    }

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
