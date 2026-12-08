package com.mywallet.activities;

import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsetsController;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.mywallet.R;
import com.mywallet.databinding.ActivityTcpClientBinding;
import com.mywallet.network.AuthSessionManager;
import com.mywallet.network.TcpSocketClient;
import com.mywallet.repositories.TransactionRepository;
import com.mywallet.utils.AppToast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DecimalFormat;

/**
 * Màn hình Client TCP Socket thuần (java.net.Socket) kết nối trực tiếp tới ServerSocket:9090.
 * Hiển thị rõ ràng chu trình: socket() -> connect() -> write() -> read() -> close().
 */
public class TcpClientActivity extends AppCompatActivity {

    private ActivityTcpClientBinding binding;
    private final DecimalFormat fmt = new DecimalFormat("#,###");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityTcpClientBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        configureLightStatus();

        binding.etTcpHost.setText(TcpSocketClient.resolveHost(this));
        binding.etTcpPort.setText(String.valueOf(TcpSocketClient.resolvePort(this)));
        refreshTraceText();

        binding.btnTcpBack.setOnClickListener(v -> finish());
        binding.btnSaveTcpEndpoint.setOnClickListener(v -> {
            String host = binding.etTcpHost.getText().toString().trim();
            int port = TcpSocketClient.DEFAULT_TCP_PORT;
            try { port = Integer.parseInt(binding.etTcpPort.getText().toString().trim()); } catch (Exception ignored) {}
            TcpSocketClient.saveEndpoint(this, host, port);
            AppToast.success(this, "Đã lưu địa chỉ TCP: " + host + ":" + port);
        });

        binding.btnClearTcpLog.setOnClickListener(v -> {
            TcpSocketClient.clearTraceHistory();
            refreshTraceText();
        });

        binding.btnTcpPing.setOnClickListener(v -> executeTcp("PING", null));
        binding.btnTcpWallets.setOnClickListener(v -> executeTcp("GET_WALLETS", null));
        binding.btnTcpSyncTx.setOnClickListener(v -> executeTcp("GET_TRANSACTIONS", null));
        binding.btnTcpTransferDemo.setOnClickListener(v -> {
            if (!AuthSessionManager.getInstance(this).isLoggedIn()) {
                AppToast.info(this, "Vui lòng đăng nhập tài khoản trước để chuyển tiền qua TCP!");
                return;
            }
            try {
                JSONObject p = new JSONObject();
                p.put("fromWallet", "Wallet");
                p.put("toWallet", "Bank");
                p.put("amount", 10000L);
                p.put("note", "Demo TCP Socket 10k");
                executeTcp("TRANSFER", p);
            } catch (Exception ignored) {}
        });
    }

    private void executeTcp(String cmd, JSONObject params) {
        binding.tvTcpStatusBadge.setText("ĐANG NỐI KẾT");
        highlightSteps(false, false, false, false);

        TcpSocketClient.sendCommandAsync(this, cmd, params, res -> {
            refreshTraceText();
            if (res.connected && res.success) {
                binding.tvTcpStatusBadge.setText("TCP OK · " + res.latencyMs + "ms");
                highlightSteps(true, true, true, true);
                binding.tvTcpResultSummary.setText(formatSummary(res));
                AppToast.success(this, "TCP " + cmd + " thành công (" + res.latencyMs + "ms)");
                if ("TRANSFER".equals(cmd) || "GET_TRANSACTIONS".equals(cmd)) {
                    TransactionRepository.getInstance(this).syncWithServerAsync(null);
                }
            } else if (res.connected) {
                binding.tvTcpStatusBadge.setText("TỪ CHỐI");
                highlightSteps(true, true, true, true);
                binding.tvTcpResultSummary.setText("Server TCP (" + res.host + ":" + res.port + ") phản hồi:\n" + res.message);
                AppToast.info(this, res.message);
            } else {
                binding.tvTcpStatusBadge.setText("MẤT KẾT NỐI");
                highlightSteps(true, false, false, false);
                binding.tvTcpResultSummary.setText("Không kết nối được TCP " + res.host + ":" + res.port
                        + "\nHãy kiểm tra Server TCP cổng 9090 hoặc adb reverse tcp:9090 tcp:9090");
                AppToast.error(this, "Không kết nối được TCP " + res.host + ":" + res.port);
            }
        });
    }

    private String formatSummary(TcpSocketClient.TcpResponse res) {
        StringBuilder sb = new StringBuilder();
        sb.append("Lệnh: ").append(res.cmd).append("  ·  ")
                .append(res.host).append(":").append(res.port)
                .append("  (").append(res.latencyMs).append("ms)\n");
        sb.append(res.message);
        if (res.data instanceof JSONArray arr) {
            sb.append("\nSố bản ghi từ MySQL: ").append(arr.length());
            int max = Math.min(arr.length(), 4);
            for (int i = 0; i < max; i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                if (o.has("balance")) {
                    sb.append("\n • ").append(o.optString("name")).append(": ")
                            .append(fmt.format(o.optLong("balance"))).append("đ");
                } else if (o.has("title")) {
                    sb.append("\n • ").append(o.optString("title")).append(" (")
                            .append(fmt.format(o.optLong("amount"))).append("đ)");
                }
            }
        } else if (res.data instanceof JSONObject obj) {
            if (obj.has("users")) {
                sb.append("\nMySQL: ").append(obj.optLong("users")).append(" Tài khoản · ")
                        .append(obj.optLong("wallets")).append(" Ví · ")
                        .append(obj.optLong("transactions")).append(" Giao dịch");
            }
        }
        return sb.toString();
    }

    private void refreshTraceText() {
        java.util.List<String> list = TcpSocketClient.getTraceHistory();
        if (list.isEmpty()) {
            binding.tvTcpTraceLog.setText("Chưa có gói tin TCP nào được gửi.");
            return;
        }
        StringBuilder sb = new StringBuilder();
        int max = Math.min(list.size(), 25);
        for (int i = 0; i < max; i++) {
            sb.append(list.get(i)).append('\n');
        }
        binding.tvTcpTraceLog.setText(sb.toString().trim());
    }

    private void highlightSteps(boolean s1, boolean s2, boolean s3, boolean s4) {
        styleStep(binding.stepSocket, s1);
        styleStep(binding.stepConnect, s2);
        styleStep(binding.stepWriteRead, s3);
        styleStep(binding.stepClose, s4);
    }

    private void styleStep(TextView tv, boolean active) {
        tv.setBackgroundResource(active ? R.drawable.bg_badge_blue : R.drawable.bg_root_subswitch_container);
        tv.setTextColor(active ? Color.parseColor("#1D4ED8") : Color.parseColor("#334155"));
    }

    private void configureLightStatus() {
        getWindow().setStatusBarColor(Color.parseColor("#F0F6FD"));
        getWindow().setNavigationBarColor(Color.parseColor("#F0F6FD"));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                c.setSystemBarsAppearance(WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        }
    }
}
