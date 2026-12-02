package com.xctrack.sps;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.Camera;
import android.os.Bundle;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.widget.Toast;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

import java.util.Collections;

public class QrScanActivity extends Activity implements SurfaceHolder.Callback, Camera.PreviewCallback {
    private Camera camera;
    private SurfaceView surface;
    private boolean done = false;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        surface = new SurfaceView(this);
        setContentView(surface);
        surface.getHolder().addCallback(this);
    }

    @Override public void surfaceCreated(SurfaceHolder h) {
        try {
            camera = Camera.open();
            camera.setDisplayOrientation(90);
            Camera.Parameters p = camera.getParameters();
            Camera.Size s = p.getPreviewSize();
            p.setPreviewFormat(android.graphics.ImageFormat.NV21);
            camera.setParameters(p);
            camera.setPreviewDisplay(h);
            camera.setPreviewCallback(this);
            camera.startPreview();
        } catch (Exception e) {
            Toast.makeText(this, "Camera error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    @Override public void onPreviewFrame(byte[] data, Camera cam) {
        if (done || data == null || camera == null) return;
        Camera.Size s = camera.getParameters().getPreviewSize();
        com.google.zxing.PlanarYUVLuminanceSource src = new com.google.zxing.PlanarYUVLuminanceSource(
                data, s.width, s.height, 0, 0, s.width, s.height, false);
        try {
            Result r = new MultiFormatReader().decodeWithState(new com.google.zxing.BinaryBitmap(
                    new HybridBinarizer(src)));
            done = true;
            Intent i = new Intent();
            i.putExtra("qr", r.getText());
            setResult(RESULT_OK, i);
            finish();
        } catch (Exception ignored) {}
    }

    @Override public void surfaceChanged(SurfaceHolder h, int f, int w, int ht) {}
    @Override public void surfaceDestroyed(SurfaceHolder h) {
        if (camera != null) {
            camera.setPreviewCallback(null);
            camera.stopPreview();
            camera.release();
            camera = null;
        }
    }
}
