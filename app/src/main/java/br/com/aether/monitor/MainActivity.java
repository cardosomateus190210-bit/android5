package br.com.aether.monitor;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * AETHER Android client. It displays the original v5.1 dashboard hosted by
 * the ESP32 on the same local network. No cloud or credentials required.
 *
 * Android 9+ blocks unencrypted HTTP by default, so the app explicitly
 * permits HTTP for the ESP32 LAN server (see network_security_config.xml).
 */
public class MainActivity extends Activity {
    private static final String DEFAULT_IP = "192.168.88.208";
    private static final int CREATE_CSV_REQUEST = 501;
    private WebView dashboard;
    private ProgressBar progress;
    private View offlinePanel;
    private TextView tvStatus;
    private TextView tvIP;
    private TextView offlineIP;
    private String currentIp;
    private boolean pageFailed = false;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);

        getWindow().setStatusBarColor(Color.rgb(8, 19, 33));
        getWindow().setNavigationBarColor(Color.rgb(8, 19, 33));
        if (Build.VERSION.SDK_INT >= 29) {
            getWindow().setNavigationBarContrastEnforced(false);
        }

        View root = findViewById(R.id.root);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            int top;
            int bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout());
                top = bars.top;
                bottom = bars.bottom;
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = insets.getSystemWindowInsetBottom();
            }
            view.setPadding(0, top, 0, bottom);
            return insets;
        });

        prefs = getSharedPreferences("aether_mobile", MODE_PRIVATE);
        currentIp = prefs.getString("device_ip", DEFAULT_IP);
        if (!isPrivateIPv4(currentIp)) currentIp = DEFAULT_IP;

        dashboard = findViewById(R.id.dashboard);
        progress = findViewById(R.id.progress);
        offlinePanel = findViewById(R.id.offlinePanel);
        tvStatus = findViewById(R.id.tvStatus);
        tvIP = findViewById(R.id.tvIP);
        offlineIP = findViewById(R.id.offlineIP);

        WebSettings webSettings = dashboard.getSettings();
        webSettings.setJavaScriptEnabled(true);
        webSettings.setDomStorageEnabled(true);
        webSettings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        webSettings.setAllowFileAccess(false);
        webSettings.setAllowContentAccess(false);
        webSettings.setAllowFileAccessFromFileURLs(false);
        webSettings.setAllowUniversalAccessFromFileURLs(false);
        webSettings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        dashboard.setBackgroundColor(Color.rgb(8, 19, 33));

        dashboard.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                if (isStationUri(Uri.parse(url))) {
                    pageFailed = false;
                    progress.setVisibility(View.VISIBLE);
                    tvStatus.setText(R.string.connecting);
                    tvStatus.setTextColor(getColor(R.color.cyan));
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                progress.setVisibility(View.GONE);
                if (!pageFailed && isStationUri(Uri.parse(url))) {
                    offlinePanel.setVisibility(View.GONE);
                    dashboard.setVisibility(View.VISIBLE);
                    tvStatus.setText(R.string.connected);
                    tvStatus.setTextColor(getColor(R.color.mint));
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        WebResourceError error) {
                if (request.isForMainFrame()) showOffline();
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request,
                                            WebResourceResponse response) {
                if (request.isForMainFrame() && response.getStatusCode() >= 400) {
                    showOffline();
                }
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return interceptNavigation(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return interceptNavigation(Uri.parse(url));
            }
        });

        // WebView does not save file attachments itself. Export CSV using the
        // Android document picker, so no storage permissions are needed.
        dashboard.setDownloadListener((url, userAgent, contentDisposition,
                                       mimeType, contentLength) -> {
            Uri u = Uri.parse(url);
            if (isStationUri(u) && "/api/csv".equals(u.getPath())) {
                chooseCsvDestination();
            } else {
                toast("Download externo bloqueado.");
            }
        });

        findViewById(R.id.btnRefresh).setOnClickListener(v -> loadDashboard());
        findViewById(R.id.btnSettings).setOnClickListener(v -> showIpDialog());
        findViewById(R.id.btnTryAgain).setOnClickListener(v -> loadDashboard());
        findViewById(R.id.btnChangeIP).setOnClickListener(v -> showIpDialog());

        loadDashboard();
    }

    private boolean interceptNavigation(Uri uri) {
        if (isStationUri(uri)) {
            if ("/api/csv".equals(uri.getPath())) {
                chooseCsvDestination();
                return true;
            }
            return false;
        }
        toast("O app abre somente o painel local do AETHER.");
        return true;
    }

    private boolean isStationUri(Uri uri) {
        return uri != null
                && "http".equalsIgnoreCase(uri.getScheme())
                && currentIp.equals(uri.getHost())
                && (uri.getPort() == -1 || uri.getPort() == 80);
    }

    private void loadDashboard() {
        tvIP.setText(currentIp);
        offlineIP.setText("http://" + currentIp);
        pageFailed = false;
        offlinePanel.setVisibility(View.GONE);
        dashboard.setVisibility(View.VISIBLE);
        progress.setVisibility(View.VISIBLE);
        tvStatus.setText(R.string.connecting);
        tvStatus.setTextColor(getColor(R.color.cyan));
        dashboard.stopLoading();
        dashboard.loadUrl("http://" + currentIp + "/");
    }

    private void showOffline() {
        pageFailed = true;
        progress.setVisibility(View.GONE);
        dashboard.setVisibility(View.GONE);
        offlinePanel.setVisibility(View.VISIBLE);
        tvStatus.setText(R.string.not_connected);
        tvStatus.setTextColor(getColor(R.color.red));
    }

    private void showIpDialog() {
        EditText editText = new EditText(this);
        editText.setSingleLine(true);
        editText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        editText.setText(currentIp);
        editText.setSelectAllOnFocus(true);
        editText.setHint("192.168.88.208");

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("IP da ESP32")
                .setMessage("Digite o IP local que aparece no Monitor Serial. Ex.: 192.168.88.208")
                .setView(editText)
                .setPositiveButton("Conectar", null)
                .setNegativeButton("Cancelar", (d, which) -> d.dismiss())
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String ip = normalizeIp(editText.getText().toString());
                    if (!isPrivateIPv4(ip)) {
                        editText.setError("Digite um IPv4 privado valido.");
                        return;
                    }
                    currentIp = ip;
                    prefs.edit().putString("device_ip", currentIp).apply();
                    dialog.dismiss();
                    loadDashboard();
                }));
        dialog.show();
    }

    /** Accept plain IPv4 or pasted URL such as http://192.168.88.208/. */
    private static String normalizeIp(String raw) {
        String s = raw.trim();
        if (s.startsWith("http://")) s = s.substring(7);
        if (s.startsWith("https://")) s = s.substring(8);
        if (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    /** Restrict user-selected hosts to private LAN IPv4, not remote websites. */
    private static boolean isPrivateIPv4(String value) {
        if (value == null || !value.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")) {
            return false;
        }
        String[] parts = value.split("\\.");
        int[] n = new int[4];
        try {
            for (int i = 0; i < 4; i++) {
                n[i] = Integer.parseInt(parts[i]);
                if (n[i] < 0 || n[i] > 255) return false;
            }
        } catch (NumberFormatException ex) {
            return false;
        }
        return n[0] == 10
                || (n[0] == 172 && n[1] >= 16 && n[1] <= 31)
                || (n[0] == 192 && n[1] == 168);
    }

    private void chooseCsvDestination() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/csv");
        intent.putExtra(Intent.EXTRA_TITLE, "AETHER_historico.csv");
        try {
            startActivityForResult(intent, CREATE_CSV_REQUEST);
        } catch (ActivityNotFoundException ex) {
            toast("O seletor de arquivos nao esta disponivel.");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == CREATE_CSV_REQUEST
                && resultCode == RESULT_OK && data != null && data.getData() != null) {
            downloadCsv(data.getData(), currentIp);
        }
    }

    private void downloadCsv(Uri destination, String ip) {
        toast("Salvando historico...");
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL("http://" + ip + "/api/csv")
                        .openConnection();
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(10000);
                conn.setRequestProperty("Accept", "text/csv");
                if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
                    throw new IllegalStateException("Resposta HTTP " + conn.getResponseCode());
                }
                try (InputStream in = conn.getInputStream();
                     OutputStream out = getContentResolver().openOutputStream(destination, "w")) {
                    if (out == null) throw new IllegalStateException("Arquivo indisponivel");
                    byte[] buffer = new byte[4096];
                    int len;
                    while ((len = in.read(buffer)) != -1) out.write(buffer, 0, len);
                }
                runOnUiThread(() -> toast("CSV salvo com sucesso!"));
            } catch (Exception e) {
                runOnUiThread(() -> toast("Erro ao salvar CSV: confira o Wi-Fi."));
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onBackPressed() {
        if (dashboard.canGoBack() && offlinePanel.getVisibility() != View.VISIBLE) {
            dashboard.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (dashboard != null) {
            dashboard.stopLoading();
            dashboard.destroy();
        }
        super.onDestroy();
    }
}
