package com.t32342330.modularaiagent;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public final class MainActivity extends Activity {
    private static final int MEDIA_PERMISSION_REQUEST = 41;
    private static final String PREFERENCES = "assistant_client";
    private static final String SERVER_URL = "server_url";

    private EditText serverAddress;
    private WebView webView;
    private PermissionRequest pendingMediaRequest;
    private String[] pendingAndroidPermissions;
    private Uri connectedServer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildInterface();
    }

    private void buildInterface() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(16, 16, 16, 0);

        TextView instructions = new TextView(this);
        instructions.setText("Connect to your assistant using its HTTPS address.");
        root.addView(instructions);

        LinearLayout connectRow = new LinearLayout(this);
        connectRow.setOrientation(LinearLayout.HORIZONTAL);

        serverAddress = new EditText(this);
        serverAddress.setSingleLine(true);
        serverAddress.setHint("https://assistant.example.com");
        serverAddress.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_URI);
        serverAddress.setText(getPreferences(MODE_PRIVATE).getString(SERVER_URL, ""));
        connectRow.addView(serverAddress, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        Button connectButton = new Button(this);
        connectButton.setText("Connect");
        connectButton.setOnClickListener(view -> connect());
        connectRow.addView(connectButton);
        root.addView(connectRow);

        webView = new WebView(this);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        webView.setWebChromeClient(new SecureMediaWebChromeClient());
        root.addView(webView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        setContentView(root);
    }

    private void connect() {
        Uri uri = Uri.parse(serverAddress.getText().toString().trim());
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
            serverAddress.setError("Enter a valid HTTPS server address");
            return;
        }

        String address = uri.toString();
        connectedServer = uri;
        getPreferences(MODE_PRIVATE).edit().putString(SERVER_URL, address).apply();
        webView.loadUrl(address);
    }

    private boolean isCurrentSecureOrigin(Uri origin) {
        return connectedServer != null
                && "https".equalsIgnoreCase(origin.getScheme())
                && origin.getScheme().equalsIgnoreCase(connectedServer.getScheme())
                && equalIgnoreCase(origin.getHost(), connectedServer.getHost())
                && effectivePort(origin) == effectivePort(connectedServer);
    }

    private static boolean equalIgnoreCase(String left, String right) {
        return left != null && right != null && left.equalsIgnoreCase(right);
    }

    private static int effectivePort(Uri uri) {
        return uri.getPort() == -1 ? 443 : uri.getPort();
    }

    private final class SecureMediaWebChromeClient extends WebChromeClient {
        @Override
        public void onPermissionRequest(PermissionRequest request) {
            runOnUiThread(() -> handleMediaPermission(request));
        }

        @Override
        public void onPermissionRequestCanceled(PermissionRequest request) {
            if (pendingMediaRequest == request) {
                pendingMediaRequest = null;
                pendingAndroidPermissions = null;
            }
        }
    }

    private void handleMediaPermission(PermissionRequest request) {
        if (pendingMediaRequest != null || !isCurrentSecureOrigin(request.getOrigin())) {
            request.deny();
            return;
        }

        List<String> webResources = new ArrayList<>();
        List<String> androidPermissions = new ArrayList<>();
        for (String resource : request.getResources()) {
            if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resource)
                    && checkSelfPermission(Manifest.permission.CAMERA)
                    != PackageManager.PERMISSION_GRANTED) {
                androidPermissions.add(Manifest.permission.CAMERA);
                webResources.add(resource);
            } else if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource)
                    && checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                    != PackageManager.PERMISSION_GRANTED) {
                androidPermissions.add(Manifest.permission.RECORD_AUDIO);
                webResources.add(resource);
            } else if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resource)
                    || PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource)) {
                webResources.add(resource);
            }
        }

        if (webResources.isEmpty()) {
            request.deny();
            return;
        }

        if (androidPermissions.isEmpty()) {
            request.grant(webResources.toArray(new String[0]));
            return;
        }

        pendingMediaRequest = request;
        pendingAndroidPermissions = webResources.toArray(new String[0]);
        requestPermissions(androidPermissions.toArray(new String[0]), MEDIA_PERMISSION_REQUEST);
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != MEDIA_PERMISSION_REQUEST || pendingMediaRequest == null) {
            return;
        }

        boolean allGranted = grantResults.length > 0;
        for (int result : grantResults) {
            allGranted &= result == PackageManager.PERMISSION_GRANTED;
        }

        if (allGranted) {
            pendingMediaRequest.grant(pendingAndroidPermissions);
        } else {
            pendingMediaRequest.deny();
        }
        pendingMediaRequest = null;
        pendingAndroidPermissions = null;
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            webView.setWebChromeClient(null);
            webView.destroy();
        }
        super.onDestroy();
    }
}
