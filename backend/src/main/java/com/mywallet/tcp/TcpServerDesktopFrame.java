package com.mywallet.tcp;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Giao diện Desktop thuần Java Swing cho Chương trình Server TCP (không qua trình duyệt Web).
 * Trực quan hóa từng bước chu trình có nối kết: socket() -> bind() -> listen() -> accept() -> read() -> write() -> close().
 */
@Component
public class TcpServerDesktopFrame implements TcpWalletServer.TcpMonitorListener {

    private static final Color BG_ROOT = Color.decode("#F0F6FD");
    private static final Color SURFACE = Color.WHITE;
    private static final Color SURFACE_SOFT = Color.decode("#EBF4FC");
    private static final Color BORDER = Color.decode("#D4E5F7");
    private static final Color PRIMARY = Color.decode("#3B82F6");
    private static final Color PRIMARY_TINT = Color.decode("#D0EAFB");
    private static final Color TEXT_MAIN = Color.decode("#0F172A");
    private static final Color TEXT_SUB = Color.decode("#475569");
    private static final Color GREEN = Color.decode("#059669");
    private static final Color GREEN_BG = Color.decode("#ECFDF5");

    private final TcpWalletServer tcpServer;

    private JFrame frame;
    private JLabel lblServerState;
    private JLabel lblTotalConn;
    private JLabel lblDbStats;
    private JTextArea txtLog;
    private DefaultTableModel tableModel;

    private JLabel pillBind;
    private JLabel pillAccept;
    private JLabel pillRead;
    private JLabel pillWrite;
    private JLabel pillClose;

    public TcpServerDesktopFrame(TcpWalletServer tcpServer) {
        this.tcpServer = tcpServer;
    }

    @PostConstruct
    public void initWindow() {
        tcpServer.addListener(this);
        if (GraphicsEnvironment.isHeadless()) {
            return;
        }
        SwingUtilities.invokeLater(this::buildAndShowGui);
    }

    private void buildAndShowGui() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}

        frame = new JFrame("My Wallet — Chương trình Server TCP Socket (Port " + tcpServer.getTcpPort() + ")");
        frame.setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);
        frame.setSize(1020, 680);
        frame.setLocationRelativeTo(null);
        frame.getContentPane().setBackground(BG_ROOT);
        frame.setLayout(new BorderLayout(12, 12));

        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(BG_ROOT);
        root.setBorder(new EmptyBorder(14, 14, 14, 14));

        // 1. TOP HEADER BAR
        JPanel header = cardPanel(new BorderLayout(12, 8));
        JPanel titleCol = new JPanel();
        titleCol.setOpaque(false);
        titleCol.setLayout(new BoxLayout(titleCol, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Chương trình Server TCP — Chế độ có nối kết (ServerSocket)");
        title.setFont(new Font("Segoe UI", Font.BOLD, 17));
        title.setForeground(TEXT_MAIN);
        JLabel sub = new JLabel("Chu trình TCP: socket() -> bind(" + tcpServer.getTcpPort() + ") -> listen() -> accept() -> read() -> write() -> close()  |  Đồng bộ MySQL");
        sub.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        sub.setForeground(TEXT_SUB);
        titleCol.add(title);
        titleCol.add(Box.createVerticalStrut(3));
        titleCol.add(sub);
        header.add(titleCol, BorderLayout.WEST);

        JPanel rightStatus = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        rightStatus.setOpaque(false);
        lblServerState = makeBadge("LISTEN · TCP :" + tcpServer.getTcpPort(), GREEN_BG, GREEN);
        lblTotalConn = makeBadge("Phiên TCP: 0", PRIMARY_TINT, PRIMARY);
        lblDbStats = makeBadge("MySQL: Đang đồng bộ...", SURFACE_SOFT, TEXT_SUB);

        JButton btnTestTcp = new JButton("Test TCP Local");
        btnTestTcp.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btnTestTcp.setBackground(PRIMARY);
        btnTestTcp.setForeground(Color.WHITE);
        btnTestTcp.setFocusPainted(false);
        btnTestTcp.addActionListener(e -> runSelfTcpTest());

        rightStatus.add(lblDbStats);
        rightStatus.add(lblTotalConn);
        rightStatus.add(lblServerState);
        rightStatus.add(btnTestTcp);
        header.add(rightStatus, BorderLayout.EAST);

        // 2. TCP SLIDE STATE FLOW PANEL (5 stages matching teacher slide)
        JPanel flowPanel = cardPanel(new BorderLayout(8, 8));
        JLabel flowTitle = new JLabel("TRẠNG THÁI CHU TRÌNH XỬ LÝ TCP SOCKET TRỰC TIẾP (CLIENT <-> SERVER)");
        flowTitle.setFont(new Font("Segoe UI", Font.BOLD, 11));
        flowTitle.setForeground(PRIMARY);
        flowPanel.add(flowTitle, BorderLayout.NORTH);

        JPanel pillsRow = new JPanel(new GridLayout(1, 5, 10, 0));
        pillsRow.setOpaque(false);
        pillBind = makeStageCard("1. SERVER INIT", "socket() -> bind() -> listen()");
        pillAccept = makeStageCard("2. KẾT NỐI TCP", "connect() <-> accept()");
        pillRead = makeStageCard("3. NHẬN DỮ LIỆU", "Client write() -> Server read()");
        pillWrite = makeStageCard("4. XỬ LÝ & TRẢ VỀ", "MySQL -> Server write()");
        pillClose = makeStageCard("5. ĐÓNG KẾT NỐI", "Server/Client close()");
        pillsRow.add(pillBind);
        pillsRow.add(pillAccept);
        pillsRow.add(pillRead);
        pillsRow.add(pillWrite);
        pillsRow.add(pillClose);
        flowPanel.add(pillsRow, BorderLayout.CENTER);

        JPanel topStack = new JPanel(new BorderLayout(10, 10));
        topStack.setOpaque(false);
        topStack.add(header, BorderLayout.NORTH);
        topStack.add(flowPanel, BorderLayout.CENTER);
        root.add(topStack, BorderLayout.NORTH);

        // 3. CENTER SPLIT: CONNECTIONS TABLE + REAL-TIME TRACE LOG
        tableModel = new DefaultTableModel(
                new Object[]{"#", "Thời gian", "Client IP:Port", "Tài khoản", "Lệnh TCP", "Kết quả", "Thời lượng"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        JTable table = new JTable(tableModel);
        table.setRowHeight(26);
        table.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        table.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 12));
        table.getTableHeader().setBackground(SURFACE_SOFT);
        table.setSelectionBackground(PRIMARY_TINT);

        JPanel tableCard = cardPanel(new BorderLayout(6, 6));
        JLabel tblLbl = new JLabel("Các phiên TCP Socket từ Client (Android APK / Thiết bị)");
        tblLbl.setFont(new Font("Segoe UI", Font.BOLD, 13));
        tblLbl.setForeground(TEXT_MAIN);
        tableCard.add(tblLbl, BorderLayout.NORTH);
        tableCard.add(new JScrollPane(table), BorderLayout.CENTER);

        txtLog = new JTextArea();
        txtLog.setEditable(false);
        txtLog.setFont(new Font("Consolas", Font.PLAIN, 12));
        txtLog.setForeground(TEXT_MAIN);
        txtLog.setBackground(SURFACE_SOFT);
        txtLog.setBorder(new EmptyBorder(8, 10, 8, 10));

        JPanel logCard = cardPanel(new BorderLayout(6, 6));
        JPanel logHead = new JPanel(new BorderLayout());
        logHead.setOpaque(false);
        JLabel logLbl = new JLabel("Nhật ký gói tin TCP (accept -> read -> MySQL -> write -> close)");
        logLbl.setFont(new Font("Segoe UI", Font.BOLD, 13));
        logLbl.setForeground(TEXT_MAIN);
        JButton btnClear = new JButton("Xóa log");
        btnClear.addActionListener(e -> txtLog.setText(""));
        logHead.add(logLbl, BorderLayout.WEST);
        logHead.add(btnClear, BorderLayout.EAST);
        logCard.add(logHead, BorderLayout.NORTH);
        logCard.add(new JScrollPane(txtLog), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableCard, logCard);
        split.setResizeWeight(0.45);
        split.setDividerSize(8);
        split.setBorder(null);
        split.setOpaque(false);
        root.add(split, BorderLayout.CENTER);

        frame.setContentPane(root);
        frame.setVisible(true);

        if (tcpServer.isListening()) {
            highlightStage(pillBind, true);
            appendLog("[SERVER] socket() -> bind(0.0.0.0:" + tcpServer.getTcpPort() + ") -> listen() ĐANG SẴN SÀNG CHỜ CLIENT");
        }
        refreshStats();
    }

    private void runSelfTcpTest() {
        new Thread(() -> {
            try (Socket sock = new Socket()) {
                sock.connect(new InetSocketAddress("127.0.0.1", tcpServer.getTcpPort()), 2000);
                BufferedWriter out = new BufferedWriter(new OutputStreamWriter(sock.getOutputStream(), StandardCharsets.UTF_8));
                BufferedReader in = new BufferedReader(new InputStreamReader(sock.getInputStream(), StandardCharsets.UTF_8));
                out.write("{\"cmd\":\"PING\"}\n");
                out.flush();
                in.readLine();
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> appendLog("[TEST-ERR] " + ex.getMessage()));
            }
        }).start();
    }

    @Override
    public void onTcpStage(String stage, String clientAddr, String summary) {
        SwingUtilities.invokeLater(() -> {
            if (frame == null) return;
            highlightStage(pillBind, "BIND_LISTEN".equals(stage));
            highlightStage(pillAccept, "ACCEPT".equals(stage));
            highlightStage(pillRead, "READ".equals(stage));
            highlightStage(pillWrite, "WRITE".equals(stage));
            highlightStage(pillClose, "CLOSE".equals(stage));
            appendLog("[TCP] " + summary);
        });
    }

    @Override
    public void onTcpSessionCompleted(TcpWalletServer.TcpSessionRecord r) {
        SwingUtilities.invokeLater(() -> {
            if (frame == null) return;
            String user = "guest".equals(r.username) ? "Khách" : "@" + r.username;
            tableModel.insertRow(0, new Object[]{
                    "#" + r.seq,
                    r.timestamp,
                    r.clientAddress,
                    user,
                    r.command,
                    r.success ? "Thành công" : "Từ chối",
                    r.durationMs + "ms"
            });
            if (tableModel.getRowCount() > 80) {
                tableModel.removeRow(tableModel.getRowCount() - 1);
            }
            refreshStats();
        });
    }

    private void refreshStats() {
        if (lblTotalConn == null) return;
        lblTotalConn.setText("Phiên TCP: " + tcpServer.getTotalTcpConnections());
        try {
            Map<String, Object> db = tcpServer.getDbSummary();
            lblDbStats.setText("MySQL: " + db.get("users") + " User · " + db.get("wallets") + " Ví · " + db.get("transactions") + " Giao dịch");
        } catch (Exception ignored) {}
    }

    private void appendLog(String line) {
        if (txtLog == null) return;
        txtLog.append(line + "\n");
        txtLog.setCaretPosition(txtLog.getDocument().getLength());
    }

    private JPanel cardPanel(LayoutManager layout) {
        JPanel p = new JPanel(layout);
        p.setBackground(SURFACE);
        p.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER, 1, true),
                new EmptyBorder(10, 12, 10, 12)
        ));
        return p;
    }

    private JLabel makeBadge(String text, Color bg, Color fg) {
        JLabel l = new JLabel(text);
        l.setOpaque(true);
        l.setBackground(bg);
        l.setForeground(fg);
        l.setFont(new Font("Segoe UI", Font.BOLD, 12));
        l.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER, 1, true),
                new EmptyBorder(5, 10, 5, 10)
        ));
        return l;
    }

    private JLabel makeStageCard(String head, String body) {
        JLabel l = new JLabel("<html><div style='text-align:center'><b>" + head + "</b><br/><span style='font-size:10px'>" + body + "</span></div></html>", SwingConstants.CENTER);
        l.setOpaque(true);
        l.setBackground(SURFACE_SOFT);
        l.setForeground(TEXT_MAIN);
        l.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        l.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER, 1, true),
                new EmptyBorder(8, 6, 8, 6)
        ));
        return l;
    }

    private void highlightStage(JLabel card, boolean active) {
        if (card == null) return;
        card.setBackground(active ? PRIMARY : SURFACE_SOFT);
        card.setForeground(active ? Color.WHITE : TEXT_MAIN);
    }
}
