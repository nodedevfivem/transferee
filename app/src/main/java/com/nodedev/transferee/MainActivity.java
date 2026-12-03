package com.nodedev.transferee;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.Manifest;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;

import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hosts the live Transferee web app (nodedevfivem.github.io/qrdrop) and adds
 * native extras through the window.TransfereeAndroid bridge:
 * QR scanner, saving received files to Download/Transferee, share, copy,
 * keep-screen-on, and opening saved files.
 */
public class MainActivity extends Activity {

    public static final String EXTRA_URL = "url";
    static final String HOST = "nodedevfivem.github.io";
    static final String HOME = "https://" + HOST + "/qrdrop/";
    private static final int REQ_FILES = 4101;
    private static final int REQ_CAMERA = 4102;
    private static final Pattern CODE_IN_URL = Pattern.compile("#c=(\\d{6})");
    private static final Pattern CODE_ONLY = Pattern.compile("^\\s*(\\d{6})\\s*$");

    private WebView web;
    private ValueCallback<Uri[]> fileCallback;

    private final Map<Integer, OutputStream> outs = new HashMap<>();
    private final Map<Integer, Uri> uris = new HashMap<>();
    private final Map<Integer, String> mimes = new HashMap<>();
    private int nextId = 1;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        web.setBackgroundColor(0xFF0D0E10);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);
        s.setUserAgentString(s.getUserAgentString() + " TransfereeApp/" + BuildConfigVersion.name(this));

        web.addJavascriptInterface(new Bridge(), "TransfereeAndroid");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                String scheme = u.getScheme() == null ? "" : u.getScheme();
                if (scheme.equals("blob") || scheme.equals("data")) return false;
                if (HOST.equals(u.getHost()) && u.getPath() != null && u.getPath().startsWith("/qrdrop")) return false;
                if (scheme.equals("file")) return false;
                // anything else (privacy page, main site, other links) opens in the phone's browser
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (ActivityNotFoundException ignored) { }
                return true;
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) view.loadUrl("file:///android_asset/offline.html");
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
                pick.addCategory(Intent.CATEGORY_OPENABLE);
                pick.setType("*/*");
                pick.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE);
                try {
                    startActivityForResult(Intent.createChooser(pick, "Choose files to send"), REQ_FILES);
                } catch (ActivityNotFoundException e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }
        });

        web.loadUrl(startUrl(getIntent()));
    }

    private String startUrl(Intent intent) {
        if (intent != null) {
            String u = intent.getStringExtra(EXTRA_URL);
            if (u == null && intent.getData() != null) u = intent.getData().toString();
            if (u != null && u.startsWith("https://" + HOST + "/qrdrop")) return u;
        }
        return HOME;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        String u = intent.getStringExtra(EXTRA_URL);
        if (u == null && intent.getData() != null) u = intent.getData().toString();
        if (u != null) openCodeFromText(u);
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        IntentResult scan = IntentIntegrator.parseActivityResult(requestCode, resultCode, data);
        if (scan != null) {
            if (scan.getContents() != null) openCodeFromText(scan.getContents());
            return;
        }
        if (requestCode == REQ_FILES) {
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null) {
                List<Uri> list = new ArrayList<>();
                ClipData clip = data.getClipData();
                if (clip != null) {
                    for (int i = 0; i < clip.getItemCount(); i++) list.add(clip.getItemAt(i).getUri());
                } else if (data.getData() != null) {
                    list.add(data.getData());
                }
                result = list.toArray(new Uri[0]);
            }
            if (fileCallback != null) fileCallback.onReceiveValue(result);
            fileCallback = null;
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    /** Accepts a scanned QR text or link and opens that transfer. */
    private void openCodeFromText(String text) {
        String code = null;
        Matcher m = CODE_IN_URL.matcher(text);
        if (m.find() && text.contains(HOST)) code = m.group(1);
        else {
            Matcher m2 = CODE_ONLY.matcher(text);
            if (m2.find()) code = m2.group(1);
        }
        if (code == null) {
            if (text.startsWith("https://" + HOST + "/qrdrop")) { web.loadUrl(text); return; }
            Toast.makeText(this, "That isn't a Transferee QR code", Toast.LENGTH_LONG).show();
            return;
        }
        String current = web.getUrl();
        if (current != null && current.startsWith(HOME)) {
            web.evaluateJavascript("location.hash='#c=" + code + "'", null);
        } else {
            web.loadUrl(HOME + "#c=" + code);
        }
    }

    /** Ask for the camera first, then open the scanner. */
    private void requestScan() {
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) startScanner();
        else requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode != REQ_CAMERA) return;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) startScanner();
        else Toast.makeText(this, "Transferee needs the camera to scan QR codes. You can allow it in Settings.", Toast.LENGTH_LONG).show();
    }

    private void startScanner() {
        try {
            IntentIntegrator ii = new IntentIntegrator(this);
            ii.setCaptureActivity(ScanActivity.class);
            ii.setDesiredBarcodeFormats(IntentIntegrator.QR_CODE);
            ii.setPrompt("Point at a Transferee QR code");
            ii.setBeepEnabled(false);
            ii.setOrientationLocked(true);
            ii.initiateScan();
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't open the scanner: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onDestroy() {
        for (Integer id : new ArrayList<>(outs.keySet())) abort(id);
        if (web != null) web.destroy();
        super.onDestroy();
    }

    private void abort(int id) {
        OutputStream o = outs.remove(id);
        try { if (o != null) o.close(); } catch (Exception ignored) { }
        Uri u = uris.remove(id);
        mimes.remove(id);
        if (u != null) {
            try { getContentResolver().delete(u, null, null); } catch (Exception ignored) { }
        }
    }

    /** Methods callable from the web app as window.TransfereeAndroid.* (run on a background thread). */
    public class Bridge {

        @JavascriptInterface
        public String version() { return BuildConfigVersion.name(MainActivity.this); }

        @JavascriptInterface
        public void scanQr() { runOnUiThread(MainActivity.this::requestScan); }

        @JavascriptInterface
        public int openFile(String name, String mime) {
            try {
                if (mime == null || mime.isEmpty()) mime = "application/octet-stream";
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                v.put(MediaStore.MediaColumns.MIME_TYPE, mime);
                v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Transferee");
                v.put(MediaStore.MediaColumns.IS_PENDING, 1);
                ContentResolver cr = getContentResolver();
                Uri uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                if (uri == null) return -1;
                OutputStream out = cr.openOutputStream(uri, "w");
                if (out == null) return -1;
                synchronized (outs) {
                    int id = nextId++;
                    outs.put(id, out);
                    uris.put(id, uri);
                    mimes.put(id, mime);
                    return id;
                }
            } catch (Exception e) {
                return -1;
            }
        }

        @JavascriptInterface
        public boolean write(int id, String base64) {
            OutputStream out = outs.get(id);
            if (out == null) return false;
            try {
                out.write(Base64.decode(base64, Base64.DEFAULT));
                return true;
            } catch (Exception e) {
                return false;
            }
        }

        @JavascriptInterface
        public boolean closeFile(int id) {
            OutputStream out = outs.remove(id);
            Uri uri = uris.get(id);
            if (out == null || uri == null) return false;
            try {
                out.close();
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.IS_PENDING, 0);
                getContentResolver().update(uri, v, null, null);
                return true;
            } catch (Exception e) {
                return false;
            }
        }

        @JavascriptInterface
        public void abortFile(int id) { abort(id); }

        @JavascriptInterface
        public void openSaved(int id) {
            Uri uri = uris.get(id);
            if (uri == null) return;
            String mime = mimes.get(id);
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_VIEW);
                i.setDataAndType(uri, mime == null ? "*/*" : mime);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try {
                    startActivity(Intent.createChooser(i, "Open with"));
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(MainActivity.this, "No app can open this file. It's in Download/Transferee.", Toast.LENGTH_LONG).show();
                }
            });
        }

        @JavascriptInterface
        public void share(String text) {
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TEXT, text);
                startActivity(Intent.createChooser(i, "Share link"));
            });
        }

        @JavascriptInterface
        public void copy(String text) {
            runOnUiThread(() -> {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Transferee", text));
            });
        }

        @JavascriptInterface
        public void keepAwake(boolean on) {
            runOnUiThread(() -> {
                if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }
    }
}
