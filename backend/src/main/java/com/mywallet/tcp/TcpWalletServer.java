package com.mywallet.tcp;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.mywallet.admin.service.ServerMonitorService;
import com.mywallet.modules.users.UserEntity;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Chương trình Server TCP có nối kết thuần túy (java.net.ServerSocket):
 * Chu trình chuẩn: socket() -> bind() -> listen() -> accept() -> read() -> write() -> close().
 */
@Service
public class TcpWalletServer {

    private static final Logger log = LoggerFactory.getLogger(TcpWalletServer.class);
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
            .withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    public interface TcpMonitorListener {
        void onTcpStage(String stage, String clientAddr, String summary);
        void onTcpSessionCompleted(TcpSessionRecord record);
    }

    public static class TcpSessionRecord {
        public long seq;
        public String timestamp;
        public String clientAddress;
        public String username;
        public String command;
        public String requestPreview;
        public String responsePreview;
        public boolean success;
        public long durationMs;
        public String stepsTrace;
    }

    @Value("${app.tcp.port:9090}")
    private int tcpPort;

    private final TcpCommandProcessor processor;
    private final ServerMonitorService monitorService;
    private final ObjectMapper mapper = JsonMapper.builder().build();
    private final ExecutorService workerPool = Executors.newCachedThreadPool();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicLong totalTcpConnections = new AtomicLong(0);
    private final AtomicLong sessionSeq = new AtomicLong(1);
    private final Deque<TcpSessionRecord> recentSessions = new ConcurrentLinkedDeque<>();
    private final List<TcpMonitorListener> listeners = new CopyOnWriteArrayList<>();

    private ServerSocket serverSocket;
    private Thread acceptThread;

    public TcpWalletServer(TcpCommandProcessor processor, ServerMonitorService monitorService) {
        this.processor = processor;
        this.monitorService = monitorService;
    }

    @PostConstruct
    public void start() {
        if (!running.compareAndSet(false, true)) return;
        acceptThread = new Thread(this::runServerLoop, "mywallet-tcp-server");
        acceptThread.setDaemon(true);
        acceptThread.start();
    }

    @PreDestroy
    public void stop() {
        running.set(false);
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (Exception ignored) {}
        workerPool.shutdownNow();
    }

    public void addListener(TcpMonitorListener l) {
        if (l != null) listeners.add(l);
    }

    public int getTcpPort() {
        return tcpPort;
    }

    public boolean isListening() {
        return running.get() && serverSocket != null && !serverSocket.isClosed();
    }

    public long getTotalTcpConnections() {
        return totalTcpConnections.get();
    }

    public List<TcpSessionRecord> getRecentSessions() {
        return new ArrayList<>(recentSessions);
    }

    public Map<String, Object> getDbSummary() {
        return processor.dbSummary();
    }

    private void runServerLoop() {
        try {
            // 1. socket() + bind() + listen()
            serverSocket = new ServerSocket();
            serverSocket.setReuseAddress(true);
            serverSocket.bind(new InetSocketAddress(tcpPort), 50);

            notifyStage("BIND_LISTEN", "0.0.0.0:" + tcpPort,
                    "socket() -> bind(" + tcpPort + ") -> listen(backlog=50)");
            log.info("[TCP-SERVER] socket() -> bind(0.0.0.0:{}) -> listen() SAN SANG!", tcpPort);

            while (running.get() && !serverSocket.isClosed()) {
                // 2. accept() - Cho ket noi TCP tu Client
                Socket clientSocket = serverSocket.accept();
                totalTcpConnections.incrementAndGet();
                workerPool.submit(() -> handleTcpClient(clientSocket));
            }
        } catch (Exception e) {
            if (running.get()) {
                log.error("[TCP-SERVER] Loi ServerSocket: {}", e.getMessage());
            }
        }
    }

    private void handleTcpClient(Socket clientSocket) {
        long startNs = System.nanoTime();
        String clientAddr = clientSocket.getRemoteSocketAddress() != null
                ? clientSocket.getRemoteSocketAddress().toString().replaceFirst("^/", "")
                : "unknown";

        String username = "guest";
        String role = "GUEST";
        Long userId = null;
        String avatarUrl = null;
        String cmd = "UNKNOWN";
        String rawLine = "";
        boolean ok = false;
        String respJson = "";

        try (Socket sock = clientSocket;
             BufferedReader in = new BufferedReader(new InputStreamReader(sock.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter out = new BufferedWriter(new OutputStreamWriter(sock.getOutputStream(), StandardCharsets.UTF_8))) {

            sock.setSoTimeout(8000);
            notifyStage("ACCEPT", clientAddr, "accept() <- Ket noi TCP tu Client " + clientAddr);

            // 3. read() - Doc du lieu Client gui len qua luong TCP
            rawLine = in.readLine();
            if (rawLine == null || rawLine.isBlank()) {
                return;
            }
            notifyStage("READ", clientAddr, "read() <- Nhan " + rawLine.length() + " bytes tu " + clientAddr);

            @SuppressWarnings("unchecked")
            Map<String, Object> req = mapper.readValue(rawLine, Map.class);
            cmd = req.get("cmd") != null ? String.valueOf(req.get("cmd")).trim().toUpperCase(Locale.ROOT) : "PING";

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("cmd", cmd);
            response.put("transport", "TCP_SOCKET_" + tcpPort);
            response.put("serverTime", TS_FMT.format(Instant.now()));

            try {
                Object data;
                String msg;
                switch (cmd) {
                    case "PING" -> {
                        data = processor.dbSummary();
                        msg = "PONG · Server TCP (port " + tcpPort + ") & MySQL hoat dong on dinh";
                    }
                    case "LOGIN" -> {
                        data = processor.processLogin(req);
                        if (data instanceof Map<?, ?> p && p.get("user") instanceof Map<?, ?> u) {
                            Object un = u.get("username");
                            Object rl = u.get("role");
                            Object av = u.get("avatarUrl");
                            Object uidObj = u.get("id");
                            if (un != null) username = String.valueOf(un);
                            if (rl != null) role = String.valueOf(rl);
                            if (av != null) avatarUrl = String.valueOf(av);
                            if (uidObj instanceof Number n) userId = n.longValue();
                            monitorService.registerUserAvatar(username, avatarUrl);
                        }
                        msg = "Dang nhap qua TCP Socket thanh cong";
                    }
                    case "GET_OVERVIEW" -> {
                        data = processor.dbSummary();
                        msg = "Thong ke MySQL qua TCP Socket";
                    }
                    case "GET_WALLETS" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId();
                        username = u.getUsername();
                        role = u.getRole();
                        avatarUrl = u.getAvatarUrl();
                        data = processor.getWallets(u);
                        msg = "Tai danh sach vi tu MySQL qua TCP";
                    }
                    case "TRANSFER" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId();
                        username = u.getUsername();
                        role = u.getRole();
                        avatarUrl = u.getAvatarUrl();
                        data = processor.transferWallets(u, req);
                        msg = "Chuyen tien qua TCP Socket thanh cong";
                    }
                    case "GET_TRANSACTIONS" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId();
                        username = u.getUsername();
                        role = u.getRole();
                        avatarUrl = u.getAvatarUrl();
                        data = processor.getTransactions(u);
                        msg = "Tai danh sach giao dich tu MySQL qua TCP";
                    }
                    case "ADD_TRANSACTION", "SYNC_TRANSACTIONS" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId();
                        username = u.getUsername();
                        role = u.getRole();
                        avatarUrl = u.getAvatarUrl();
                        data = processor.addOrSyncTransactions(u, req);
                        msg = "Dong bo giao dich vao MySQL qua TCP thanh cong";
                    }
                    default -> throw new IllegalArgumentException("Lenh TCP khong ho tro: " + cmd);
                }

                ok = true;
                response.put("success", true);
                response.put("message", msg);
                response.put("data", data);
            } catch (Exception bizEx) {
                ok = false;
                response.put("success", false);
                response.put("message", bizEx.getMessage() != null ? bizEx.getMessage() : "Loi xu ly TCP");
            }

            // 4. write() - Gui ket qua tu Server ve Client qua TCP OutputStream
            respJson = mapper.writeValueAsString(response);
            out.write(respJson);
            out.write('\n');
            out.flush();
            notifyStage("WRITE", clientAddr, "write() -> Gui phan hoi " + cmd + " (" + respJson.length() + " bytes)");

        } catch (Exception ex) {
            log.warn("[TCP-SERVER] Loi phien TCP {}: {}", clientAddr, ex.getMessage());
        } finally {
            // 5. close() - Dong socket ket noi sau khi hoan tat
            notifyStage("CLOSE", clientAddr, "close() <- Dong socket phien " + clientAddr);
            long latencyMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);

            TcpSessionRecord rec = new TcpSessionRecord();
            rec.seq = sessionSeq.getAndIncrement();
            rec.timestamp = TS_FMT.format(Instant.now());
            rec.clientAddress = clientAddr;
            rec.username = username;
            rec.command = cmd;
            rec.requestPreview = shorten(rawLine, 120);
            rec.responsePreview = shorten(respJson, 120);
            rec.success = ok;
            rec.durationMs = latencyMs;
            rec.stepsTrace = "socket() -> accept() -> read(" + cmd + ") -> MySQL -> write() -> close()";

            recentSessions.addFirst(rec);
            while (recentSessions.size() > 150) {
                recentSessions.pollLast();
            }
            for (TcpMonitorListener l : listeners) {
                try { l.onTcpSessionCompleted(rec); } catch (Exception ignored) {}
            }

            // Ghi nhan them vao ServerMonitorService de App Admin & Web Admin cung theo doi
            monitorService.recordRequest(
                    userId,
                    username,
                    role,
                    avatarUrl,
                    clientAddr.split(":")[0],
                    "Android-TCP-Socket/" + tcpPort,
                    "TCP",
                    "/tcp/" + cmd.toLowerCase(Locale.ROOT),
                    ok ? 200 : 400,
                    latencyMs,
                    true
            );
        }
    }

    private void notifyStage(String stage, String addr, String summary) {
        for (TcpMonitorListener l : listeners) {
            try { l.onTcpStage(stage, addr, summary); } catch (Exception ignored) {}
        }
    }

    private String shorten(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max - 3) + "..." : s;
    }

    private String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
