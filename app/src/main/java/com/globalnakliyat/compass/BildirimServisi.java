package com.globalnakliyat.compass;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.RingtoneManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import androidx.core.app.NotificationCompat;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

public class BildirimServisi extends Service {
    private final Handler handler = new Handler();
    private String sonSeferId = null;
    private String sonMesajImza = null;
    private static final String KANAL_ID = "global_compass_uyari";

    @Override
    public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(KANAL_ID, "Global Compass Bildirimleri", NotificationManager.IMPORTANCE_HIGH);
            ch.enableVibration(true);
            getSystemService(NotificationManager.class).createNotificationChannel(ch);
        }
        handler.postDelayed(kontrolGorevi, 5000);
    }

    private final Runnable kontrolGorevi = new Runnable() {
        @Override
        public void run() {
            new Thread(() -> kontrolEt()).start();
            handler.postDelayed(this, 8000);
        }
    };

    private void kontrolEt() {
        try {
            SharedPreferences sp = getSharedPreferences("gc_prefs", MODE_PRIVATE);
            String baseUrl = sp.getString("server_url", "");
            String sofor = sp.getString("aktif_sofor", "");
            if (baseUrl.isEmpty() || sofor.isEmpty()) return;

            URL u = new URL(baseUrl + "/api/veri?sofor=" + URLEncoder.encode(sofor, "UTF-8") + "&t=" + System.currentTimeMillis());
            HttpURLConnection conn = (HttpURLConnection) u.openConnection();
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();

            JSONObject d = new JSONObject(sb.toString());
            JSONObject sf = d.optJSONObject("sefer");
            if (sf != null && sf.has("id")) {
                String sfId = String.valueOf(sf.opt("id"));
                if (sonSeferId != null && !sonSeferId.equals(sfId)) {
                    bildirimGoster(1001, "🚛 YENİ İŞ EMRİ ATANDI!", sf.optString("yukleme_yeri") + " ➔ " + sf.optString("bosaltma_yeri"));
                }
                sonSeferId = sfId;
            }

            JSONArray msjArr = d.optJSONArray("mesajlar");
            if (msjArr != null && msjArr.length() > 0) {
                for (int i = 0; i < msjArr.length(); i++) {
                    JSONObject m = msjArr.getJSONObject(i);
                    String g = m.optString("gonderen", "").toUpperCase();
                    if (g.equals("OPERASYON") || g.equals("MERKEZ") || g.equals("ADMIN")) {
                        String imza = m.optString("id", m.optString("tarih") + "|" + m.optString("mesaj"));
                        if (sonMesajImza != null && !sonMesajImza.equals(imza)) {
                            bildirimGoster(1002, "💬 MERKEZDEN YENİ MESAJ!", m.optString("mesaj"));
                        }
                        sonMesajImza = imza;
                        break;
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    private void bildirimGoster(int id, String baslik, String icerik) {
        Intent i = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder b = new NotificationCompat.Builder(this, KANAL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(baslik)
            .setContentText(icerik)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
            .setAutoCancel(true)
            .setContentIntent(pi);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(id, b.build());
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
