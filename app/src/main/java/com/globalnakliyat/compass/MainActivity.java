package com.globalnakliyat.compass;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

public class MainActivity extends AppCompatActivity {
    private WebView webView;
    private static final String VARSAYILAN_URL = "https://trycloudflare.com";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{
                    Manifest.permission.POST_NOTIFICATIONS,
                    Manifest.permission.ACCESS_FINE_LOCATION
                }, 101);
            }
        }

        SharedPreferences sp = getSharedPreferences("gc_prefs", MODE_PRIVATE);
        String url = sp.getString("server_url", VARSAYILAN_URL);

        webView = new WebView(this);
        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setGeolocationEnabled(true);
        ws.setMediaPlaybackRequiresUserGesture(false);

        webView.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public void soforKaydet(String ad) {
                sp.edit().putString("aktif_sofor", ad).apply();
            }
        }, "AndroidBridge");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String u) {
                view.evaluateJavascript(
                    "setInterval(function(){ try { if(typeof AKTIF_SOFOR !== 'undefined' && AKTIF_SOFOR && AKTIF_SOFOR.ad_soyad){ AndroidBridge.soforKaydet(AKTIF_SOFOR.ad_soyad); } } catch(e){} }, 3000);",
                    null
                );
            }
            @Override
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                sunucuAdresSor(sp);
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
                callback.invoke(origin, true, false);
            }
        });

        setContentView(webView);
        webView.loadUrl(url);

        startService(new Intent(this, BildirimServisi.class));
    }

    private void sunucuAdresSor(SharedPreferences sp) {
        EditText inp = new EditText(this);
        inp.setText(sp.getString("server_url", VARSAYILAN_URL));
        new AlertDialog.Builder(this)
            .setTitle("Sunucu Bağlantı Adresi")
            .setMessage("Güncel Cloudflare / Sunucu adresini girin:")
            .setView(inp)
            .setPositiveButton("Bağlan", (d, w) -> {
                String yeni = inp.getText().toString().trim();
                if (!yeni.startsWith("http")) yeni = "https://" + yeni;
                sp.edit().putString("server_url", yeni).apply();
                webView.loadUrl(yeni);
            })
            .setCancelable(false)
            .show();
    }

    @Override
    public void onBackPressed() {
        if (webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }
}
