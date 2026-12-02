package com.xctrack.sps;

import android.Manifest;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {
    private static final int REQ_PERM = 100;
    private static final int REQ_QR = 200;
    private static final String[] PERMS = Build.VERSION.SDK_INT >= 33
            ? new String[]{Manifest.permission.CAMERA, Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_BACKGROUND_LOCATION, Manifest.permission.POST_NOTIFICATIONS}
            : new String[]{Manifest.permission.CAMERA, Manifest.permission.ACCESS_FINE_LOCATION};

    private TextView status;
    private EditText memberField;
    private Button btnStart, btnStop, btnUploadLast, btnLogin, btnQr, btnProgression;
    private File lastIgc;
    private String lastFlightId;
    private String lastTrust;
    private long takeoffMs;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (RecorderService.ACTION_FLIGHT_SAVED.equals(i.getAction())) {
                String path = i.getStringExtra(RecorderService.EXTRA_IGC_PATH);
                if (path != null) lastIgc = new File(path);
                onFlightLanded();
            }
        }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        SPSClient.getInstance().init(this);

        status = findViewById(R.id.status);
        memberField = findViewById(R.id.memberField);
        btnStart = findViewById(R.id.btnStart);
        btnStop = findViewById(R.id.btnStop);
        btnUploadLast = findViewById(R.id.btnUploadLast);
        btnLogin = findViewById(R.id.btnLogin);
        btnQr = findViewById(R.id.btnQr);
        btnProgression = findViewById(R.id.btnProgression);

        if (SPSClient.getInstance().isLoggedIn()) {
            memberField.setText(SPSClient.getInstance().getMemberId());
            setStatus("Logged in: " + SPSClient.getInstance().getMemberId());
        }

        if (!hasPerms()) ActivityCompat.requestPermissions(this, PERMS, REQ_PERM);

        btnLogin.setOnClickListener(v -> {
            String id = memberField.getText().toString().trim();
            if (id.isEmpty()) { toast("Enter member ID"); return; }
            SPSClient.getInstance().login(id);
            setStatus("Logged in: " + id);
        });
        btnQr.setOnClickListener(v -> {
            if (!hasPerms()) { ActivityCompat.requestPermissions(this, PERMS, REQ_PERM); return; }
            startActivityForResult(new Intent(this, QrScanActivity.class), REQ_QR);
        });
        btnStart.setOnClickListener(v -> {
            if (!SPSClient.getInstance().isLoggedIn()) { toast("Login first"); return; }
            takeoffMs = System.currentTimeMillis();
            startService(new Intent(this, RecorderService.class).setAction(RecorderService.ACTION_START));
            setStatus("Recording GPS + IGC...");
        });
        btnStop.setOnClickListener(v -> {
            startService(new Intent(this, RecorderService.class).setAction(RecorderService.ACTION_STOP));
            setStatus("Flight stopped — saving...");
        });
        btnUploadLast.setOnClickListener(v -> {
            if (lastIgc == null) { toast("No flight saved yet"); return; }
            uploadIgc(lastIgc);
        });
        btnProgression.setOnClickListener(v -> {
            if (!SPSClient.getInstance().isLoggedIn()) { toast("Login first"); return; }
            Intent i = new Intent(this, ProgressionActivity.class);
            i.putExtra("flight_id", lastFlightId);
            i.putExtra("initial_trust", lastTrust);
            startActivity(i);
        });

        IntentFilter filter = new IntentFilter(RecorderService.ACTION_FLIGHT_SAVED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(receiver, filter);
        }
    }

    @Override protected void onDestroy() {
        try { unregisterReceiver(receiver); } catch (Exception ignored) {}
        super.onDestroy();
    }

    private boolean hasPerms() {
        for (String p : PERMS) if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED) return false;
        return true;
    }

    @Override public void onRequestPermissionsResult(int rc, String[] p, int[] g) {
        super.onRequestPermissionsResult(rc, p, g);
        if (rc == REQ_PERM && g.length > 0 && g[0] == PackageManager.PERMISSION_GRANTED) toast("Permissions granted");
    }

    @Override protected void onActivityResult(int rc, int res, Intent data) {
        super.onActivityResult(rc, res, data);
        if (rc == REQ_QR && res == RESULT_OK && data != null) {
            String qr = data.getStringExtra("qr");
            if (qr != null) {
                // QR format from member card: member_id or "member_id|email|name"
                String id = qr.split("\\|")[0].trim();
                SPSClient.getInstance().login(id);
                memberField.setText(id);
                setStatus("Logged in via QR: " + id);
            }
        }
    }

    private void onFlightLanded() {
        String dur = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date(System.currentTimeMillis() - takeoffMs));
        new AlertDialog.Builder(this)
                .setTitle("Flight saved — " + dur)
                .setMessage("What would you like to do with this IGC flight?")
                .setPositiveButton("Upload to SPS", (d, w) -> { if (lastIgc != null) uploadIgc(lastIgc); })
                .setNeutralButton("Keep Offline", (d, w) -> toast("Flight kept on device only"))
                .setNegativeButton("Share IGC", (d, w) -> shareIgc(lastIgc))
                .show();
    }

    private void uploadIgc(File f) {
        try {
            byte[] bytes = toBytes(f);
            String b64 = Base64.encodeToString(bytes, Base64.NO_WRAP);
            String takeoff = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(new Date(takeoffMs));
            String landing = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(new Date());
            setStatus("Uploading IGC (" + bytes.length + " bytes)...");
            SPSClient.getInstance().uploadIgc(b64, "PG", takeoff, landing, new SPSClient.Callback<JSONObject>() {
                @Override public void onSuccess(JSONObject r) {
                    try {
                        lastFlightId = r.getString("flight_id");
                        lastTrust = r.getString("trust");
                        setStatus("Uploaded: " + lastFlightId + " | trust: " + lastTrust);
                        Intent i = new Intent(MainActivity.this, ProgressionActivity.class);
                        i.putExtra("flight_id", lastFlightId);
                        i.putExtra("initial_trust", lastTrust);
                        startActivity(i);
                    } catch (Exception e) { toast("Parse error: " + e.getMessage()); }
                }
                @Override public void onError(Exception e) { setStatus("Upload failed: " + e.getMessage()); }
            });
        } catch (IOException e) { toast("Read failed: " + e.getMessage()); }
    }

    private byte[] toBytes(File f) throws IOException {
        InputStream in = new FileInputStream(f);
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192]; int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close(); return out.toByteArray();
    }

    private void shareIgc(File f) {
        if (f == null) return;
        Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", f);
        Intent si = new Intent(Intent.ACTION_SEND);
        si.setType("application/octet-stream");
        si.putExtra(Intent.EXTRA_STREAM, uri);
        si.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(si, "Share IGC"));
    }

    private void setStatus(String s) { runOnUiThread(() -> status.setText(s)); }
    private void toast(String s) { runOnUiThread(() -> Toast.makeText(this, s, Toast.LENGTH_SHORT).show()); }
}
