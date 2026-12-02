package com.xctrack.sps;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.util.Log;

import java.io.File;

public class RecorderService extends Service implements LocationListener {
    public static final String ACTION_START = "start";
    public static final String ACTION_STOP = "stop";
    public static final String ACTION_FLIGHT_SAVED = "com.xctrack.sps.FLIGHT_SAVED";
    public static final String EXTRA_IGC_PATH = "igc_path";
    private static final String TAG = "Recorder";
    private static final String CHANNEL = "sps_record";

    private LocationManager lm;
    private IgcWriter writer;
    private File igcFile;
    private long startTime;

    @Override public void onCreate() {
        super.onCreate();
        createChannel();
        lm = (LocationManager) getSystemService(LOCATION_SERVICE);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) return START_NOT_STICKY;
        String action = intent.getAction();
        if (ACTION_START.equals(action)) {
            startRecording();
        } else if (ACTION_STOP.equals(action)) {
            stopRecording();
        }
        return START_STICKY;
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "SPS Recording",
                    NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            nm.createNotificationChannel(ch);
        }
    }

    private void startRecording() {
        try {
            igcFile = new File(getFilesDir(), "flight_" + System.currentTimeMillis() + ".igc");
            writer = new IgcWriter(igcFile);
            startTime = System.currentTimeMillis();
            Intent ni = new Intent(this, MainActivity.class);
            PendingIntent pi = PendingIntent.getActivity(this, 0, ni,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification.Builder b;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) b = new Notification.Builder(this, CHANNEL);
            else b = new Notification.Builder(this);
            Notification n = b.setContentTitle("SPS Flight Recording")
                    .setContentText("GPS + IGC recording active")
                    .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                    .setContentIntent(pi).build();
            startForeground(1, n);
            try {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0f, this);
            } catch (SecurityException se) {
                Log.e(TAG, "No location permission", se);
            }
        } catch (Exception e) {
            Log.e(TAG, "startRecording failed", e);
        }
    }

    private void stopRecording() {
        try { lm.removeUpdates(this); } catch (Exception ignored) {}
        if (writer != null) { writer.close(); writer = null; }
        Intent br = new Intent(ACTION_FLIGHT_SAVED);
        br.putExtra(EXTRA_IGC_PATH, igcFile != null ? igcFile.getAbsolutePath() : null);
        sendBroadcast(br);
        stopForeground(true);
        stopSelf();
    }

    @Override public void onLocationChanged(Location loc) {
        if (writer != null) writer.addFix(loc.getTime(), loc.getLatitude(), loc.getLongitude(), loc.getAltitude());
    }
    @Override public void onStatusChanged(String p, int s, Bundle b) {}
    @Override public void onProviderEnabled(String p) {}
    @Override public void onProviderDisabled(String p) {}

    @Override public IBinder onBind(Intent i) { return null; }
}
