package com.noisdois.dragonfable;

import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.app.Activity;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
    private static final String TAG = "DragonFableApk";
    private static final String GAME_ORIGIN = "https://play.dragonfable.com";
    private static final String START_URL = GAME_ORIGIN + "/game/index.html";
    private static final String AQW_SOCKET_HOST = "sock7.aq.com";
    private static final int AQW_SOCKET_PORT = 5592;
    private volatile LocalWebSocketTcpProxy aqwSocketProxy;
    private WebView webView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        configureFullscreen();
        startAqwSocketProxy();
        createAndLoadWebView(null);
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        stopAqwSocketProxy();
        super.onDestroy();
    }

    private void startAqwSocketProxy() {
        if (aqwSocketProxy != null) {
            return;
        }
        aqwSocketProxy = new LocalWebSocketTcpProxy(AQW_SOCKET_HOST, AQW_SOCKET_PORT);
        aqwSocketProxy.start();
    }

    private void stopAqwSocketProxy() {
        LocalWebSocketTcpProxy proxy = aqwSocketProxy;
        aqwSocketProxy = null;
        if (proxy != null) {
            proxy.stop();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) {
            webView.onResume();
            webView.resumeTimers();
        }
        applyImmersiveMode();
    }

    @Override
    protected void onPause() {
        if (webView != null) {
            webView.onPause();
            webView.pauseTimers();
        }
        super.onPause();
    }

    private void configureFullscreen() {
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void createAndLoadWebView(String recoveryMessage) {
        if (webView != null) {
            webView.setWebChromeClient(null);
            webView.setWebViewClient(null);
            webView.destroy();
        }

        webView = new WebView(this);
        configureWebView(webView);
        setContentView(webView);
        applyImmersiveMode();
        webView.loadUrl(START_URL);

        if (recoveryMessage != null) {
            webView.postDelayed(() -> webView.evaluateJavascript(
                    "if(window.setStatus){window.setStatus('" + recoveryMessage + "', true);}", null), 600);
        }
    }

    private void applyImmersiveMode() {
        View decorView = getWindow().getDecorView();
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            decorView.post(() -> {
                WindowInsetsController controller = decorView.getWindowInsetsController();
                if (controller != null) {
                    controller.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                    controller.setSystemBarsBehavior(
                            WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                }
            });
        } else {
            decorView.setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void configureWebView(WebView view) {
        WebView.setWebContentsDebuggingEnabled(true);
        view.setBackgroundColor(Color.BLACK);
        view.setWebViewClient(new DragonFableWebViewClient());
        view.setWebChromeClient(new DragonFableChromeClient());
        view.addJavascriptInterface(new AndroidBridge(), "AndroidBridge");
        view.setLongClickable(false);
        view.setHapticFeedbackEnabled(false);
        view.setOnLongClickListener(v -> true);
        view.setOverScrollMode(View.OVER_SCROLL_NEVER);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            view.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, true);
        }
        view.setVerticalScrollBarEnabled(false);
        view.setHorizontalScrollBarEnabled(false);

        WebSettings settings = view.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        settings.setUserAgentString(settings.getUserAgentString() + " DragonFableAndroidPrototype/0.1");

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(view, true);
    }

    private final class DragonFableChromeClient extends WebChromeClient {
        @Override
        public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
            Log.d(TAG, consoleMessage.message()
                    + " -- " + consoleMessage.sourceId()
                    + ":" + consoleMessage.lineNumber());
            return true;
        }
    }

    private final class AndroidBridge {
        @JavascriptInterface
        public void clearGameData() {
            runOnUiThread(() -> {
                if (webView != null) {
                    webView.clearCache(true);
                    webView.clearHistory();
                }
                WebStorage.getInstance().deleteAllData();
                CookieManager.getInstance().removeAllCookies(null);
                CookieManager.getInstance().flush();
            });
        }

        @JavascriptInterface
        public void exitApp() {
            runOnUiThread(() -> {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
                    finishAndRemoveTask();
                } else {
                    finish();
                }
            });
        }

        @JavascriptInterface
        public boolean isNativeMouseMode() {
            return false;
        }

        @JavascriptInterface
        public void tapWebView(float cssX, float cssY, float viewportWidth, float viewportHeight) {
            runOnUiThread(() -> {
                if (webView == null || viewportWidth <= 0 || viewportHeight <= 0) {
                    return;
                }

                float x = cssX * webView.getWidth() / viewportWidth;
                float y = cssY * webView.getHeight() / viewportHeight;
                long downTime = SystemClock.uptimeMillis();
                MotionEvent down = MotionEvent.obtain(
                        downTime,
                        downTime,
                        MotionEvent.ACTION_DOWN,
                        x,
                        y,
                        0);
                MotionEvent up = MotionEvent.obtain(
                        downTime,
                        downTime + 70,
                        MotionEvent.ACTION_UP,
                        x,
                        y,
                        0);

                try {
                    webView.dispatchTouchEvent(down);
                    webView.dispatchTouchEvent(up);
                } finally {
                    down.recycle();
                    up.recycle();
                }
            });
        }

        @JavascriptInterface
        public String getAqwSocketProxyUrl() {
            LocalWebSocketTcpProxy proxy = aqwSocketProxy;
            if (proxy == null) {
                startAqwSocketProxy();
                proxy = aqwSocketProxy;
            }
            return proxy == null ? "" : proxy.getUrl();
        }

        @JavascriptInterface
        public void recoverWebView() {
            runOnUiThread(() -> {
                if (webView == null) {
                    return;
                }
                webView.onResume();
                webView.resumeTimers();
                webView.setAlpha(0.99f);
                webView.invalidate();
                webView.requestLayout();
                webView.postDelayed(() -> {
                    if (webView != null) {
                        webView.setAlpha(1f);
                        webView.invalidate();
                    }
                }, 120);
            });
        }

        @JavascriptInterface
        public String fetchText(String urlString) {
            Uri uri = Uri.parse(urlString);
            if (!isSupportedHttpsHost(uri)) {
                return "";
            }

            HttpURLConnection connection = null;
            try {
                URL url = new URL(urlString);
                connection = (HttpURLConnection) url.openConnection();
                connection.setConnectTimeout(5000);
                connection.setReadTimeout(6000);
                connection.setInstanceFollowRedirects(true);
                connection.setRequestProperty("User-Agent", "Mozilla/5.0 DragonFableAndroidPrototype/0.6");
                connection.setRequestProperty("Referer", urlString);

                int code = connection.getResponseCode();
                InputStream stream = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
                if (stream == null || code >= 400) {
                    return "";
                }

                return new String(readAllBytes(stream), StandardCharsets.ISO_8859_1);
            } catch (IOException error) {
                Log.w(TAG, "fetchText failed: " + urlString, error);
                return "";
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }
    }

    private final class DragonFableWebViewClient extends WebViewClient {
        @Override
        public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
            Log.e(TAG, "WebView render process gone. didCrash=" + detail.didCrash()
                    + ", priority=" + detail.rendererPriorityAtExit());

            if (view != null) {
                if (view.getParent() instanceof ViewGroup) {
                    ((ViewGroup) view.getParent()).removeView(view);
                }
                view.destroy();
            }

            if (webView == view) {
                webView = null;
            }

            createAndLoadWebView("WebView reiniciada apos falha grafica. Se repetir, troque o renderer em Config.");
            return true;
        }

        @TargetApi(23)
        @Override
        public void onReceivedError(
                WebView view,
                WebResourceRequest request,
                WebResourceError error) {
            super.onReceivedError(view, request, error);
            if (request.isForMainFrame()) {
                showWebError("Erro de rede ao carregar a pagina inicial.");
            }
        }

        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            return intercept(request.getUrl());
        }

        @SuppressWarnings("deprecation")
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, String url) {
            return intercept(Uri.parse(url));
        }

        private WebResourceResponse intercept(Uri uri) {
            if (!isSupportedHttpsHost(uri)) {
                return null;
            }

            String path = uri.getPath();
            if ("aq.battleon.com".equals(uri.getHost())
                    && ("/game/adventurequest.html".equals(path) || "/game/web".equals(path))) {
                return assetResponse("www/adventurequest.html", "text/html");
            }

            if ("play.mechquest.com".equals(uri.getHost())
                    && ("/game/mechquest.html".equals(path) || "/game/web.asp".equals(path))) {
                return assetResponse("www/mechquest.html", "text/html");
            }

            if ("game.aq.com".equals(uri.getHost())
                    && ("/game/aqw.html".equals(path) || "/game/".equals(path))) {
                return assetResponse("www/aqw.html", "text/html");
            }

            if ("/game/dragonfable.html".equals(path)) {
                return assetResponse("www/dragonfable.html", "text/html");
            }

            if ("/game/index.html".equals(path) || "/game/".equals(path)) {
                return assetResponse("www/index.html", "text/html");
            }

            String prefix = "/game/app_assets/";
            if (path != null && path.startsWith(prefix)) {
                String assetPath = path.substring(prefix.length());
                return assetResponse(assetPath, mimeType(assetPath));
            }

            return null;
        }

        private void showWebError(String message) {
            if (webView == null) {
                return;
            }
            String escaped = message.replace("\\", "\\\\").replace("'", "\\'");
            webView.post(() -> webView.evaluateJavascript(
                    "if(window.setStatus){window.setStatus('" + escaped + "', true);}", null));
        }

        private WebResourceResponse assetResponse(String assetPath, String mimeType) {
            try {
                InputStream stream = getAssets().open(assetPath);
                Map<String, String> headers = corsHeaders(null);
                return new WebResourceResponse(mimeType, "UTF-8", 200, "OK", headers, stream);
            } catch (IOException ignored) {
                return null;
            }
        }

        private Map<String, String> corsHeaders(String origin) {
            Map<String, String> headers = new HashMap<>();
            headers.put("Access-Control-Allow-Origin", origin == null || origin.isEmpty() ? "*" : origin);
            headers.put("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
            headers.put("Access-Control-Allow-Headers", "*");
            headers.put("Cross-Origin-Embedder-Policy", "credentialless");
            headers.put("Cross-Origin-Opener-Policy", "same-origin");
            return headers;
        }

        private String mimeType(String path) {
            String lower = path.toLowerCase(Locale.US);
            if (lower.endsWith(".html")) {
                return "text/html";
            }
            if (lower.endsWith(".js")) {
                return "application/javascript";
            }
            if (lower.endsWith(".wasm")) {
                return "application/wasm";
            }
            if (lower.endsWith(".json")) {
                return "application/json";
            }
            if (lower.endsWith(".map")) {
                return "application/json";
            }
            if (lower.endsWith(".css")) {
                return "text/css";
            }
            if (lower.endsWith(".swf")) {
                return "application/x-shockwave-flash";
            }
            if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
                return "image/jpeg";
            }
            if (lower.endsWith(".png")) {
                return "image/png";
            }
            if (lower.endsWith(".gif")) {
                return "image/gif";
            }
            return "application/octet-stream";
        }
    }

    private static boolean isSupportedHttpsHost(Uri uri) {
        return "https".equals(uri.getScheme())
                && ("play.dragonfable.com".equals(uri.getHost())
                || "game.aq.com".equals(uri.getHost())
                || "aq.battleon.com".equals(uri.getHost())
                || "play.mechquest.com".equals(uri.getHost()));
    }

    private static byte[] readAllBytes(InputStream input) throws IOException {
        try (InputStream stream = input; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[16 * 1024];
            int read;
            while ((read = stream.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        }
    }

    private static final class LocalWebSocketTcpProxy {
        private final String targetHost;
        private final int targetPort;
        private volatile boolean running;
        private volatile int localPort;
        private ServerSocket serverSocket;

        LocalWebSocketTcpProxy(String targetHost, int targetPort) {
            this.targetHost = targetHost;
            this.targetPort = targetPort;
        }

        void start() {
            running = true;
            Thread thread = new Thread(this::runServer, "AqwSocketProxy");
            thread.setDaemon(true);
            thread.start();
        }

        void stop() {
            running = false;
            closeQuietly(serverSocket);
        }

        String getUrl() {
            long deadline = System.currentTimeMillis() + 1500;
            while (running && localPort == 0 && System.currentTimeMillis() < deadline) {
                try {
                    Thread.sleep(25);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            return localPort == 0 ? "" : "ws://127.0.0.1:" + localPort;
        }

        private void runServer() {
            try (ServerSocket server = new ServerSocket(0)) {
                serverSocket = server;
                localPort = server.getLocalPort();
                Log.d(TAG, "AQW socket proxy listening on " + localPort);
                while (running) {
                    Socket webSocket = server.accept();
                    Thread clientThread = new Thread(() -> handleClient(webSocket), "AqwSocketProxyClient");
                    clientThread.setDaemon(true);
                    clientThread.start();
                }
            } catch (IOException error) {
                if (running) {
                    Log.w(TAG, "AQW socket proxy stopped unexpectedly.", error);
                }
            } finally {
                localPort = 0;
            }
        }

        private void handleClient(Socket webSocket) {
            Socket tcpSocket = null;
            try {
                webSocket.setTcpNoDelay(true);
                if (!completeHandshake(webSocket)) {
                    return;
                }

                tcpSocket = new Socket(targetHost, targetPort);
                tcpSocket.setTcpNoDelay(true);
                Socket finalTcpSocket = tcpSocket;
                Thread tcpToWebSocket = new Thread(
                        () -> copyTcpToWebSocket(finalTcpSocket, webSocket),
                        "AqwSocketProxyTcpToWs");
                tcpToWebSocket.setDaemon(true);
                tcpToWebSocket.start();

                copyWebSocketToTcp(webSocket, tcpSocket);
            } catch (IOException error) {
                Log.w(TAG, "AQW socket proxy client failed.", error);
            } finally {
                closeQuietly(tcpSocket);
                closeQuietly(webSocket);
            }
        }

        private boolean completeHandshake(Socket webSocket) throws IOException {
            InputStream input = webSocket.getInputStream();
            OutputStream output = webSocket.getOutputStream();
            String headers = readHttpHeaders(input);
            String key = null;
            for (String line : headers.split("\\r?\\n")) {
                int separator = line.indexOf(':');
                if (separator > 0 && "sec-websocket-key".equalsIgnoreCase(line.substring(0, separator).trim())) {
                    key = line.substring(separator + 1).trim();
                    break;
                }
            }
            if (key == null || key.isEmpty()) {
                return false;
            }

            String accept = websocketAcceptKey(key);
            String response = "HTTP/1.1 101 Switching Protocols\r\n"
                    + "Upgrade: websocket\r\n"
                    + "Connection: Upgrade\r\n"
                    + "Sec-WebSocket-Accept: " + accept + "\r\n"
                    + "\r\n";
            output.write(response.getBytes(StandardCharsets.US_ASCII));
            output.flush();
            return true;
        }

        private String readHttpHeaders(InputStream input) throws IOException {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            int matched = 0;
            int value;
            byte[] end = new byte[]{'\r', '\n', '\r', '\n'};
            while ((value = input.read()) != -1) {
                output.write(value);
                matched = value == end[matched] ? matched + 1 : (value == end[0] ? 1 : 0);
                if (matched == end.length || output.size() > 8192) {
                    break;
                }
            }
            return output.toString(StandardCharsets.US_ASCII.name());
        }

        private String websocketAcceptKey(String key) throws IOException {
            try {
                MessageDigest digest = MessageDigest.getInstance("SHA-1");
                byte[] hash = digest.digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11")
                        .getBytes(StandardCharsets.US_ASCII));
                return Base64.getEncoder().encodeToString(hash);
            } catch (NoSuchAlgorithmException error) {
                throw new IOException(error);
            }
        }

        private void copyWebSocketToTcp(Socket webSocket, Socket tcpSocket) {
            try {
                InputStream input = webSocket.getInputStream();
                OutputStream output = tcpSocket.getOutputStream();
                while (running && !webSocket.isClosed() && !tcpSocket.isClosed()) {
                    WebSocketFrame frame = readFrame(input);
                    if (frame == null || frame.opcode == 8) {
                        break;
                    }
                    if (frame.opcode == 1 || frame.opcode == 2 || frame.opcode == 0) {
                        output.write(frame.payload);
                        output.flush();
                    }
                }
            } catch (IOException ignored) {
            } finally {
                closeQuietly(tcpSocket);
                closeQuietly(webSocket);
            }
        }

        private void copyTcpToWebSocket(Socket tcpSocket, Socket webSocket) {
            try {
                InputStream input = tcpSocket.getInputStream();
                OutputStream output = webSocket.getOutputStream();
                byte[] buffer = new byte[4096];
                int read;
                while (running && (read = input.read(buffer)) != -1) {
                    writeFrame(output, buffer, read);
                }
            } catch (IOException ignored) {
            } finally {
                closeQuietly(tcpSocket);
                closeQuietly(webSocket);
            }
        }

        private WebSocketFrame readFrame(InputStream input) throws IOException {
            int first = input.read();
            int second = input.read();
            if (first == -1 || second == -1) {
                return null;
            }

            int opcode = first & 0x0f;
            boolean masked = (second & 0x80) != 0;
            long length = second & 0x7f;
            if (length == 126) {
                length = ((long) readRequiredByte(input) << 8) | readRequiredByte(input);
            } else if (length == 127) {
                length = 0;
                for (int i = 0; i < 8; i++) {
                    length = (length << 8) | readRequiredByte(input);
                }
            }
            if (length > 1024 * 1024) {
                throw new IOException("WebSocket frame too large: " + length);
            }

            byte[] mask = new byte[4];
            if (masked) {
                readFully(input, mask, 0, mask.length);
            }

            byte[] payload = new byte[(int) length];
            readFully(input, payload, 0, payload.length);
            if (masked) {
                for (int i = 0; i < payload.length; i++) {
                    payload[i] = (byte) (payload[i] ^ mask[i % 4]);
                }
            }
            return new WebSocketFrame(opcode, payload);
        }

        private int readRequiredByte(InputStream input) throws IOException {
            int value = input.read();
            if (value == -1) {
                throw new IOException("Unexpected end of stream");
            }
            return value & 0xff;
        }

        private void readFully(InputStream input, byte[] buffer, int offset, int length) throws IOException {
            int total = 0;
            while (total < length) {
                int read = input.read(buffer, offset + total, length - total);
                if (read == -1) {
                    throw new IOException("Unexpected end of stream");
                }
                total += read;
            }
        }

        private synchronized void writeFrame(OutputStream output, byte[] payload, int length) throws IOException {
            output.write(0x82);
            if (length <= 125) {
                output.write(length);
            } else if (length <= 65535) {
                output.write(126);
                output.write((length >> 8) & 0xff);
                output.write(length & 0xff);
            } else {
                output.write(127);
                for (int i = 7; i >= 0; i--) {
                    output.write((length >> (8 * i)) & 0xff);
                }
            }
            output.write(payload, 0, length);
            output.flush();
        }

        private static void closeQuietly(ServerSocket socket) {
            if (socket != null) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                }
            }
        }

        private static void closeQuietly(Socket socket) {
            if (socket != null) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    private static final class WebSocketFrame {
        final int opcode;
        final byte[] payload;

        WebSocketFrame(int opcode, byte[] payload) {
            this.opcode = opcode;
            this.payload = payload;
        }
    }
}
