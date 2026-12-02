package com.xctrack.sps;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Minimal IGC writer: H header + B fix records from GPS. */
public class IgcWriter {
    private final File file;
    private final FileWriter writer;
    private final SimpleDateFormat hhmmss = new SimpleDateFormat("HHmmss", Locale.US);
    private final SimpleDateFormat ddMMyy = new SimpleDateFormat("ddMMyy", Locale.US);

    public IgcWriter(File f) throws IOException {
        file = f;
        writer = new FileWriter(f, false);
        writer.write("HFDTE" + ddMMyy.format(new Date()) + "\r\n");
        writer.write("HFSPS SPS Flight Recorder\r\n");
    }

    public void addFix(long timeMs, double lat, double lon, double altMeters) {
        try {
            String time = hhmmss.format(new Date(timeMs));
            char ns = lat >= 0 ? 'N' : 'S';
            char ew = lon >= 0 ? 'E' : 'W';
            lat = Math.abs(lat); lon = Math.abs(lon);
            int latDeg = (int) lat;
            int lonDeg = (int) lon;
            int latMin = (int) ((lat - latDeg) * 60.0);
            int latThou = (int) Math.round(((lat - latDeg) * 60.0 - latMin) * 1000.0);
            int lonMin = (int) ((lon - lonDeg) * 60.0);
            int lonThou = (int) Math.round(((lon - lonDeg) * 60.0 - lonMin) * 1000.0);
            String latStr = String.format(Locale.US, "%02d%02d%03d%c", latDeg, latMin, latThou, ns);
            String lonStr = String.format(Locale.US, "%03d%02d%03d%c", lonDeg, lonMin, lonThou, ew);
            int alt = Math.max(0, (int) Math.round(altMeters));
            String rec = "B" + time + latStr + lonStr + "A" + String.format(Locale.US, "%05d", alt)
                    + String.format(Locale.US, "%05d", alt) + "\r\n";
            writer.write(rec);
        } catch (IOException ignored) {}
    }

    public void close() {
        try { writer.flush(); writer.close(); } catch (IOException ignored) {}
    }

    public File getFile() { return file; }
}
