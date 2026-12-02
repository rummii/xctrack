package com.xctrack.sps;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

public class ProgressionActivity extends AppCompatActivity {
    private TextView txtFlights, txtHours, txtCurrency, txtTrust;
    private Button btnPromote;
    private String flightId, trust;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_progression);
        txtFlights = findViewById(R.id.txtFlights);
        txtHours = findViewById(R.id.txtHours);
        txtCurrency = findViewById(R.id.txtCurrency);
        txtTrust = findViewById(R.id.txtTrust);
        btnPromote = findViewById(R.id.btnPromote);
        flightId = getIntent().getStringExtra("flight_id");
        trust = getIntent().getStringExtra("initial_trust");
        if (trust == null) trust = "self_logged";
        txtTrust.setText("Trust: " + trust);

        load();
        btnPromote.setOnClickListener(v -> promote());
    }

    private void load() {
        SPSClient.getInstance().getProgression(new SPSClient.Callback<JSONObject>() {
            @Override public void onSuccess(JSONObject r) {
                runOnUiThread(() -> {
                    try {
                        txtFlights.setText("Flights: " + r.getInt("flights_count"));
                        txtHours.setText("Hours: " + String.format("%.1f", r.getDouble("flight_hours")));
                        String st = r.getString("status");
                        txtCurrency.setText("Currency: " + st);
                        btnPromote.setVisibility("currency_met".equals(st) ? View.VISIBLE : View.GONE);
                    } catch (Exception e) { txtCurrency.setText("Error: " + e.getMessage()); }
                });
            }
            @Override public void onError(Exception e) {
                runOnUiThread(() -> txtCurrency.setText("Error: " + e.getMessage()));
            }
        });
    }

    private void promote() {
        if (flightId == null) { toast("No flight selected"); return; }
        String next;
        if ("self_logged".equals(trust)) next = "gps_tracked";
        else if ("gps_tracked".equals(trust)) next = "logger_verified";
        else if ("logger_verified".equals(trust)) next = "instructor_witnessed";
        else next = "instructor_witnessed";
        SPSClient.getInstance().promoteTrust(flightId, next, new SPSClient.Callback<JSONObject>() {
            @Override public void onSuccess(JSONObject r) {
                runOnUiThread(() -> {
                    try {
                        if (r.getBoolean("upgraded")) {
                            trust = r.getString("target_trust");
                            txtTrust.setText("Trust: " + trust);
                            toast("Promoted: " + r.getString("reason"));
                        } else toast("Not upgraded: " + r.getString("reason"));
                    } catch (Exception e) { toast("Error: " + e.getMessage()); }
                });
            }
            @Override public void onError(Exception e) { runOnUiThread(() -> toast("Error: " + e.getMessage())); }
        });
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
