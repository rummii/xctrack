package com.xctrack.sps;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class SPSClient {
    private static final String TAG = "SPSClient";
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    private static SPSClient instance;

    private final OkHttpClient http = new OkHttpClient();
    private SharedPreferences prefs;
    private String memberId;

    public static synchronized SPSClient getInstance() {
        if (instance == null) instance = new SPSClient();
        return instance;
    }

    public void init(Context ctx) {
        prefs = ctx.getApplicationContext().getSharedPreferences("sps", Context.MODE_PRIVATE);
        memberId = prefs.getString("member_id", null);
    }

    public boolean isLoggedIn() { return memberId != null && !memberId.isEmpty(); }
    public String getMemberId() { return memberId; }

    public void login(String id) {
        memberId = id.trim();
        prefs.edit().putString("member_id", memberId).apply();
    }

    public void logout() {
        memberId = null;
        prefs.edit().remove("member_id").apply();
    }

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(Exception e);
    }

    public void uploadIgc(String base64, String discipline, String takeoff, String landing,
                          Callback<JSONObject> cb) {
        try {
            JSONObject body = new JSONObject();
            body.put("member_id", memberId);
            body.put("content_b64", base64);
            body.put("discipline", discipline);
            body.put("takeoff_at", takeoff);
            body.put("landing_at", landing);
            Request req = new Request.Builder()
                    .url(SPSConfig.BASE_URL + "flights/igc")
                    .post(RequestBody.create(JSON, body.toString()))
                    .build();
            http.newCall(req).enqueue(new okhttp3.Callback() {
                public void onFailure(Call call, IOException e) { cb.onError(e); }
                public void onResponse(Call call, Response r) throws IOException {
                    try (Response resp = r) {
                        if (!resp.isSuccessful()) { cb.onError(new Exception("HTTP " + resp.code())); return; }
                        cb.onSuccess(new JSONObject(resp.body().string()));
                    } catch (Exception e) { cb.onError(e); }
                }
            });
        } catch (Exception e) { cb.onError(e); }
    }

    public void getProgression(Callback<JSONObject> cb) {
        if (!isLoggedIn()) { cb.onError(new Exception("Not logged in")); return; }
        Request req = new Request.Builder()
                .url(SPSConfig.BASE_URL + "flights/progression/" + memberId)
                .build();
        http.newCall(req).enqueue(new okhttp3.Callback() {
            public void onFailure(Call call, IOException e) { cb.onError(e); }
            public void onResponse(Call call, Response r) throws IOException {
                try (Response resp = r) {
                    if (!resp.isSuccessful()) { cb.onError(new Exception("HTTP " + resp.code())); return; }
                    cb.onSuccess(new JSONObject(resp.body().string()));
                } catch (Exception e) { cb.onError(e); }
            }
        });
    }

    public void promoteTrust(String flightId, String target, Callback<JSONObject> cb) {
        try {
            JSONObject body = new JSONObject();
            body.put("target_trust", target);
            Request req = new Request.Builder()
                    .url(SPSConfig.BASE_URL + "flights/" + flightId + "/promote-trust")
                    .post(RequestBody.create(JSON, body.toString()))
                    .build();
            http.newCall(req).enqueue(new okhttp3.Callback() {
                public void onFailure(Call call, IOException e) { cb.onError(e); }
                public void onResponse(Call call, Response r) throws IOException {
                    try (Response resp = r) {
                        if (!resp.isSuccessful()) { cb.onError(new Exception("HTTP " + resp.code())); return; }
                        cb.onSuccess(new JSONObject(resp.body().string()));
                    } catch (Exception e) { cb.onError(e); }
                }
            });
        } catch (Exception e) { cb.onError(e); }
    }
}
