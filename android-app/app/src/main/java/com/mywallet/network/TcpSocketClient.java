package com.mywallet.network;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Client TCP Socket thuần túy (java.net.Socket) giao tiếp trực tiếp với ServerSocket cổng 9090.
 * Chu trình chuẩn chế độ có nối kết: socket() -> connect() -> write() -> read() -> close().
 */
public final class TcpSocketClient {

    public static final int DEFAULT_TCP_PORT = 9090;
    private static final String PREF_TCP = "my_wallet_tcp_prefs";
    private static final String KEY_HOST = "tcp_host";
    private static final String KEY_PORT = "tcp_port";

    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final List<String> TRACE_HISTORY = Collections.synchronizedList(new ArrayList<>());

    public static final class TcpResponse {
        public final boolean connected;
        public final boolean success;
        public final String message;
        public final String cmd;
        public final String host;
        public final int port;
        public final long latencyMs;
        public final Object data; // JSONObject or JSONArray or null
        public final String rawJson;
        public final List<String> steps;

        public TcpResponse(boolean connected,
                           boolean success,
                           String message,
                           String cmd,
                           String host,
                           int port,
                           long latencyMs,
                           Object data,
                           String rawJson,
                           List<String> steps) {
            this.connected = connected;
            this.success = success;
            this.message = message;
            this.cmd = cmd;
            this.host = host;
            this.port = port;
            this.latencyMs = latencyMs;
            this.data = data;
            this.rawJson = rawJson;
            this.steps = steps;
        }
    }

    public interface TcpCallback {
        void onComplete(TcpResponse response);
    }

    private TcpSocketClient() {}

    public static String resolveHost(Context context) {
        SharedPreferences sp = context.getApplicationContext().getSharedPreferences(PREF_TCP, Context.MODE_PRIVATE);
        String saved = sp.getString(KEY_HOST, null);
        if (saved != null && !saved.trim().isEmpty()) {
            return saved.trim();
        }
        String customUrl = AuthSessionManager.getInstance(context).getCustomBaseUrl();
        if (customUrl != null && !customUrl.trim().isEmpty()) {
            try {
                String clean = customUrl.replace("http://", "").replace("https://", "");
                int colon = clean.indexOf(':');
                int slash = clean.indexOf('/');
                int end = colon > 0 ? colon : (slash > 0 ? slash : clean.length());
                String extracted = clean.substring(0, end).trim();
                if (!extracted.isEmpty()) return extracted;
            } catch (Exception ignored) {}
        }
        boolean isEmulator = Build.FINGERPRINT.contains("generic")
                || Build.FINGERPRINT.contains("emulator")
                || Build.MODEL.contains("Emulator")
                || Build.MODEL.contains("Android SDK built for x86");
        return isEmulator ? "10.0.2.2" : "127.0.0.1";
    }

    public static int resolvePort(Context context) {
        SharedPreferences sp = context.getApplicationContext().getSharedPreferences(PREF_TCP, Context.MODE_PRIVATE);
        return sp.getInt(KEY_PORT, DEFAULT_TCP_PORT);
    }

    public static void saveEndpoint(Context context, String host, int port) {
        context.getApplicationContext().getSharedPreferences(PREF_TCP, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_HOST, host != null ? host.trim() : "")
                .putInt(KEY_PORT, port > 0 ? port : DEFAULT_TCP_PORT)
                .apply();
    }

    public static List<String> getTraceHistory() {
        synchronized (TRACE_HISTORY) {
            return new ArrayList<>(TRACE_HISTORY);
        }
    }

    public static void clearTraceHistory() {
        synchronized (TRACE_HISTORY) {
            TRACE_HISTORY.clear();
        }
    }

    public static void sendCommandAsync(Context context, String cmd, JSONObject params, TcpCallback callback) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            TcpResponse res = sendCommandBlocking(appCtx, cmd, params);
            if (callback != null) {
                MAIN.post(() -> callback.onComplete(res));
            }
        });
    }

    /**
     * Thực thi đồng bộ 1 chu trình TCP chuẩn:
     * socket() -> connect() -> write() -> read() -> close()
     */
    public static TcpResponse sendCommandBlocking(Context context, String cmd, JSONObject params) {
        String host = resolveHost(context);
        int port = resolvePort(context);
        long startNs = System.nanoTime();
        List<String> steps = new ArrayList<>();
        SimpleDateFormat fmt = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US);
        fmt.setTimeZone(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));

        Socket socket = null;
        boolean connected = false;
        try {
            JSONObject reqJson = params != null ? new JSONObject(params.toString()) : new JSONObject();
            reqJson.put("cmd", cmd);
            String token = AuthSessionManager.getInstance(context).getAccessToken();
            if (token != null && !token.isEmpty() && !reqJson.has("token")) {
                reqJson.put("token", token);
            }
            String payload = reqJson.toString();

            // Bước 1: socket()
            socket = new Socket();
            addStep(steps, fmt, "[1. CLIENT socket()] Khoi tao TCP Socket");

            // Bước 2: connect()
            socket.connect(new InetSocketAddress(host, port), 3500);
            socket.setSoTimeout(6000);
            connected = true;
            addStep(steps, fmt, "[2. CLIENT connect()] Da noi ket TCP -> " + host + ":" + port + " (Server accept)");

            // Bước 3: write()
            BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
            out.write(payload);
            out.write('\n');
            out.flush();
            addStep(steps, fmt, "[3. CLIENT write()] Gui lenh " + cmd + " (" + payload.length() + " bytes)");

            // Bước 4: read()
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            String respLine = in.readLine();
            if (respLine == null || respLine.trim().isEmpty()) {
                throw new IllegalStateException("Server dong ket noi khong phan hoi");
            }
            addStep(steps, fmt, "[4. CLIENT read()] Nhan phan hoi tu Server (" + respLine.length() + " bytes)");

            // Bước 5: close()
            socket.close();
            addStep(steps, fmt, "[5. CLIENT close()] Dong phien TCP an toan");

            JSONObject respObj = new JSONObject(respLine);
            boolean ok = respObj.optBoolean("success", false);
            String msg = respObj.optString("message", ok ? "Thanh cong" : "That bai");
            Object data = respObj.opt("data");
            long latencyMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);

            appendGlobalHistory(steps);
            return new TcpResponse(true, ok, msg, cmd, host, port, latencyMs, data, respLine, steps);
        } catch (Exception ex) {
            addStep(steps, fmt, "[ERR] " + ex.getClass().getSimpleName() + ": " + ex.getMessage());
            appendGlobalHistory(steps);
            long latencyMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
            return new TcpResponse(connected, false, ex.getMessage() != null ? ex.getMessage() : "Loi ket noi TCP",
                    cmd, host, port, latencyMs, null, "", steps);
        } finally {
            if (socket != null && !socket.isClosed()) {
                try { socket.close(); } catch (Exception ignored) {}
            }
        }
    }

    private static void addStep(List<String> steps, SimpleDateFormat fmt, String msg) {
        steps.add(fmt.format(new Date()) + "  " + msg);
    }

    private static void appendGlobalHistory(List<String> steps) {
        synchronized (TRACE_HISTORY) {
            for (int i = steps.size() - 1; i >= 0; i--) {
                TRACE_HISTORY.add(0, steps.get(i));
            }
            while (TRACE_HISTORY.size() > 80) {
                TRACE_HISTORY.remove(TRACE_HISTORY.size() - 1);
            }
        }
    }
}
