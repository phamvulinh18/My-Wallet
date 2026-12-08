package com.mywallet.activities;

import android.animation.ValueAnimator;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsetsController;
import android.view.animation.PathInterpolator;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.mywallet.R;
import com.mywallet.databinding.ActivityAdminBinding;
import com.mywallet.databinding.ItemAdminLogBinding;
import com.mywallet.databinding.ItemAdminTopologyBinding;
import com.mywallet.network.ApiClient;
import com.mywallet.network.ApiModels;
import com.mywallet.utils.AppToast;
import com.mywallet.utils.AvatarUtils;
import com.mywallet.utils.RootDialogHelper;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Màn hình Quản trị Hệ thống Client-to-Server (ROLE_ADMIN) chuẩn UI/UX Pro Max.
 */
public class AdminActivity extends AppCompatActivity {

    private static final PathInterpolator LIQUID_EASE = new PathInterpolator(0.22f, 1f, 0.36f, 1f);

    private ActivityAdminBinding binding;
    private int activeTab = 0; // 0: Connections, 1: Users, 2: Categories, 3: Logs
    private String logFilterMode = "ALL"; // ALL, API, SYS, WARN_ERR
    private String searchQuery = "";
    private boolean livePollingEnabled = true;

    private List<ApiModels.ClientConnectionDto> connsCache = new ArrayList<>();
    private List<ApiModels.AdminUserDto> usersCache = new ArrayList<>();
    private List<ApiModels.AdminCategoryDto> catsCache = new ArrayList<>();
    private List<ApiModels.ServerLogEntryDto> logsCache = new ArrayList<>();

    private String lastConnSig = "";
    private String lastLogSig = "";

    private final DecimalFormat fmt;
    private final Handler autoHandler = new Handler(Looper.getMainLooper());
    private final Runnable autoPoll = new Runnable() {
        @Override
        public void run() {
            if (livePollingEnabled) {
                loadOverview();
                if (activeTab == 0) fetchConnections(false);
                else if (activeTab == 3) fetchLogs(false);
            }
            autoHandler.postDelayed(this, 3000);
        }
    };

    public AdminActivity() {
        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.US);
        sym.setGroupingSeparator(',');
        fmt = new DecimalFormat("#,###", sym);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAdminBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        configureSystemBarsLight();
        setupListeners();
        binding.getRoot().post(() -> selectTab(0, false));
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadOverview();
        loadActiveTabData(true);
        autoHandler.removeCallbacks(autoPoll);
        autoHandler.postDelayed(autoPoll, 3000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        autoHandler.removeCallbacks(autoPoll);
    }

    private void configureSystemBarsLight() {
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

    private void setupListeners() {
        binding.btnAdminBack.setOnClickListener(v -> finish());
        binding.btnAdminRefresh.setOnClickListener(v -> {
            lastConnSig = "";
            lastLogSig = "";
            loadOverview();
            loadActiveTabData(true);
            AppToast.info(this, "Đã đồng bộ dữ liệu Server");
        });

        binding.btnToggleLive.setOnClickListener(v -> {
            livePollingEnabled = !livePollingEnabled;
            binding.tvLiveStatus.setText(livePollingEnabled ? "LIVE" : "DỪNG");
            binding.tvLiveStatus.setTextColor(Color.parseColor(livePollingEnabled ? "#047857" : "#64748B"));
            binding.btnToggleLive.setBackgroundResource(livePollingEnabled ? R.drawable.bg_badge_green : R.drawable.bg_pill_account_inactive);
            binding.viewLiveDot.setVisibility(livePollingEnabled ? View.VISIBLE : View.GONE);
            AppToast.info(this, livePollingEnabled ? "Đã bật cập nhật trực tiếp" : "Đã tạm dừng cập nhật tự động");
        });

        binding.pillTabConn.setOnClickListener(v -> selectTab(0, true));
        binding.pillTabUsers.setOnClickListener(v -> selectTab(1, true));
        binding.pillTabCats.setOnClickListener(v -> selectTab(2, true));
        binding.pillTabLogs.setOnClickListener(v -> selectTab(3, true));

        binding.btnAdminAction.setOnClickListener(v -> {
            if (activeTab == 1) showCreateUserDialog();
            else if (activeTab == 2) showCategoryDialog(null);
            else if (activeTab == 3) clearLogs();
        });

        binding.etAdminSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s != null ? s.toString().trim().toLowerCase(Locale.ROOT) : "";
                binding.btnClearAdminSearch.setVisibility(searchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                renderActiveTabFromCache();
            }
        });

        binding.btnClearAdminSearch.setOnClickListener(v -> binding.etAdminSearch.setText(""));

        binding.chipLogAll.setOnClickListener(v -> setLogFilter("ALL"));
        binding.chipLogApp.setOnClickListener(v -> setLogFilter("APP"));
        binding.chipLogWeb.setOnClickListener(v -> setLogFilter("WEB"));
        binding.chipLogAccess.setOnClickListener(v -> setLogFilter("ACCESS"));
        binding.chipLogAction.setOnClickListener(v -> setLogFilter("ACTION"));
        binding.chipLogSys.setOnClickListener(v -> setLogFilter("SYS"));
    }

    private void selectTab(int idx, boolean animate) {
        activeTab = idx;
        TextView[] pills = {binding.pillTabConn, binding.pillTabUsers, binding.pillTabCats, binding.pillTabLogs};
        for (int i = 0; i < pills.length; i++) {
            pills[i].setTextColor(i == idx ? Color.WHITE : Color.parseColor("#475569"));
        }
        glideTabIndicator(pills[idx], animate && areAnimationsAllowed());

        binding.llAdminSearchWrap.setVisibility(idx == 0 ? View.GONE : View.VISIBLE);
        binding.llLogFilterPills.setVisibility(idx == 3 ? View.VISIBLE : View.GONE);
        if (idx == 1) binding.etAdminSearch.setHint("Tìm @username, email, họ tên...");
        else if (idx == 2) binding.etAdminSearch.setHint("Tìm danh mục, người tạo...");
        else if (idx == 3) binding.etAdminSearch.setHint("Tìm @tuan, đăng nhập, ví...");

        if (idx == 0) {
            binding.tvAdminSectionTitle.setText("Thiết bị & tài khoản kết nối");
            binding.btnAdminAction.setVisibility(View.GONE);
        } else if (idx == 1) {
            binding.tvAdminSectionTitle.setText("Danh sách tài khoản người dùng");
            binding.btnAdminAction.setVisibility(View.VISIBLE);
            binding.btnAdminAction.setText("+ Tạo User");
        } else if (idx == 2) {
            binding.tvAdminSectionTitle.setText("Tất cả danh mục (Hệ thống & User)");
            binding.btnAdminAction.setVisibility(View.VISIBLE);
            binding.btnAdminAction.setText("+ Danh mục");
        } else {
            binding.tvAdminSectionTitle.setText("Nhật ký hoạt động (App & Web)");
            binding.btnAdminAction.setVisibility(View.VISIBLE);
            binding.btnAdminAction.setText("Xóa Log");
        }

        binding.svAdminContent.scrollTo(0, 0);
        loadActiveTabData(true);
    }

    private boolean areAnimationsAllowed() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled();
    }

    private void glideTabIndicator(View targetTab, boolean animate) {
        targetTab.post(() -> {
            View ind = binding.viewAdminTabIndicator;
            int w = targetTab.getWidth();
            float tx = targetTab.getLeft();
            if (w <= 0) return;

            ViewGroup.LayoutParams lp = ind.getLayoutParams();
            if (!animate) {
                lp.width = w;
                ind.setLayoutParams(lp);
                ind.setTranslationX(tx);
                return;
            }
            int startW = ind.getWidth();
            float startX = ind.getTranslationX();
            ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
            va.setDuration(240);
            va.setInterpolator(LIQUID_EASE);
            va.addUpdateListener(a -> {
                float f = (float) a.getAnimatedValue();
                ViewGroup.LayoutParams p = ind.getLayoutParams();
                p.width = Math.round(startW + (w - startW) * f);
                ind.setLayoutParams(p);
                ind.setTranslationX(startX + (tx - startX) * f);
            });
            va.start();
        });
    }

    private void setLogFilter(String mode) {
        logFilterMode = mode;
        TextView[] chips = {
                binding.chipLogAll, binding.chipLogApp, binding.chipLogWeb,
                binding.chipLogAccess, binding.chipLogAction, binding.chipLogSys
        };
        String[] modes = {"ALL", "APP", "WEB", "ACCESS", "ACTION", "SYS"};
        for (int i = 0; i < chips.length; i++) {
            boolean act = modes[i].equals(mode);
            chips[i].setBackgroundResource(act ? R.drawable.bg_pill_account_active : R.drawable.bg_pill_account_inactive);
            chips[i].setTextColor(act ? Color.WHITE : Color.parseColor("#475569"));
        }
        renderLogsFromCache();
    }

    private void loadOverview() {
        ApiClient.getService(this).adminOverview().enqueue(new Callback<ApiModels.ApiResponse<ApiModels.AdminOverviewDto>>() {
            @Override
            public void onResponse(Call<ApiModels.ApiResponse<ApiModels.AdminOverviewDto>> call,
                                   Response<ApiModels.ApiResponse<ApiModels.AdminOverviewDto>> resp) {
                if (resp.isSuccessful() && resp.body() != null && resp.body().data != null) {
                    ApiModels.AdminOverviewDto o = resp.body().data;
                    binding.tvAdminSubStatus.setText("Hoạt động " + o.uptimeSeconds + "s · Đã đồng bộ");
                    binding.tvAdmOnline.setText(String.valueOf(o.onlineClients));
                    binding.tvAdmUsers.setText(String.valueOf(o.totalUsers));
                    binding.tvAdmCats.setText(String.valueOf(o.totalCategories));
                    binding.tvAdmReqs.setText(String.valueOf(o.totalRequests));
                }
            }

            @Override
            public void onFailure(Call<ApiModels.ApiResponse<ApiModels.AdminOverviewDto>> call, Throwable t) {}
        });
    }

    private void loadActiveTabData(boolean forceRender) {
        if (activeTab == 0) fetchConnections(forceRender);
        else if (activeTab == 1) fetchUsers();
        else if (activeTab == 2) fetchCategories();
        else fetchLogs(forceRender);
    }

    private void renderActiveTabFromCache() {
        if (activeTab == 1) renderUsersFromCache();
        else if (activeTab == 2) renderCategoriesFromCache();
        else if (activeTab == 3) renderLogsFromCache();
    }

    // ==================== TAB 0: CONNECTIONS ====================

    private void fetchConnections(boolean force) {
        ApiClient.getService(this).adminConnections().enqueue(new Callback<ApiModels.ApiResponse<List<ApiModels.ClientConnectionDto>>>() {
            @Override
            public void onResponse(Call<ApiModels.ApiResponse<List<ApiModels.ClientConnectionDto>>> call,
                                   Response<ApiModels.ApiResponse<List<ApiModels.ClientConnectionDto>>> resp) {
                if (!resp.isSuccessful() || resp.body() == null || resp.body().data == null) return;
                List<ApiModels.ClientConnectionDto> list = resp.body().data;
                StringBuilder sig = new StringBuilder();
                for (ApiModels.ClientConnectionDto c : list) {
                    sig.append(c.connectionId).append(':').append(c.requestCount).append(':').append(c.state).append(';');
                }
                if (!force && sig.toString().equals(lastConnSig)) return;
                lastConnSig = sig.toString();
                connsCache = list;
                if (activeTab == 0) renderConnectionsFromCache();
            }

            @Override
            public void onFailure(Call<ApiModels.ApiResponse<List<ApiModels.ClientConnectionDto>>> call, Throwable t) {}
        });
    }

    private void renderConnectionsFromCache() {
        binding.llAdminList.removeAllViews();
        ItemAdminTopologyBinding topo = ItemAdminTopologyBinding.inflate(LayoutInflater.from(this), binding.llAdminList, false);
        binding.llAdminList.addView(topo.getRoot());

        if (connsCache.isEmpty()) {
            binding.llAdminList.addView(makeEmptyState("Chưa ghi nhận kết nối Client nào"));
            return;
        }

        for (ApiModels.ClientConnectionDto c : connsCache) {
            LinearLayout card = makeCleanCard();

            LinearLayout top = horizontalRow();
            boolean isAdm = "ADMIN".equalsIgnoreCase(c.role);
            top.addView(AvatarUtils.makeAdminAvatarView(this, c.avatarUrl, c.username, isAdm ? "#2563EB" : "#059669", 36));

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams ipLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            ipLp.setMarginStart(dp(10));
            info.setLayoutParams(ipLp);
            String uLabel = "guest".equals(c.username) ? "Khách" : ("@" + c.username);
            info.addView(makeBold(uLabel + " · " + c.clientType, "#0F172A", 14));
            info.addView(makeSub(c.requestCount + " lượt · " + c.idleSeconds + "s trước", "#475569"));
            top.addView(info);

            boolean isOn = "ONLINE".equals(c.state);
            top.addView(makePill(isOn ? "Online" : "Chờ", isOn ? "#ECFDF5" : "#FFFBEB", isOn ? "#047857" : "#B45309"));
            card.addView(top);

            View divider = makeDivider();
            card.addView(divider);

            LinearLayout foot = horizontalRow();
            TextView ep = makeSub(friendlyActionLabel(c.lastEndpoint), "#0F172A");
            ep.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            ep.setMaxLines(1);
            ep.setEllipsize(android.text.TextUtils.TruncateAt.END);
            ep.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            foot.addView(ep);

            boolean err = c.lastStatus >= 400;
            foot.addView(makePill((err ? "Từ chối" : "Thành công") + " · " + c.lastLatencyMs + "ms",
                    err ? "#FEF2F2" : "#ECFDF5", err ? "#DC2626" : "#047857"));
            card.addView(foot);

            card.setOnClickListener(v -> showConnectionDetailDialog(c));
            binding.llAdminList.addView(card);
        }
    }

    private String friendlyActionLabel(String raw) {
        if (raw == null) return "Đang kết nối";
        if (raw.contains("/auth/health")) return "Kiểm tra máy chủ";
        if (raw.contains("/auth/login")) return "Đăng nhập tài khoản";
        if (raw.contains("/auth/register")) return "Đăng ký tài khoản";
        if (raw.contains("/transactions")) return raw.startsWith("POST") ? "Thêm giao dịch mới" : "Xem giao dịch";
        if (raw.contains("/wallets/transfer")) return "Chuyển tiền ví";
        if (raw.contains("/wallets")) return "Xem số dư ví";
        if (raw.contains("/categories")) return "Tải danh mục";
        if (raw.contains("/budgets")) return "Quản lý ngân sách";
        if (raw.contains("/users/me/avatar")) return "Cập nhật ảnh đại diện";
        if (raw.contains("/users/me/onboarding")) return "Cập nhật hồ sơ & ảnh";
        if (raw.contains("/users/me")) return "Xem hồ sơ cá nhân";
        if (raw.contains("/notifications")) return "Kiểm tra thông báo";
        if (raw.contains("/admin/overview")) return "Theo dõi hệ thống";
        if (raw.contains("/admin/connections")) return "Xem thiết bị kết nối";
        if (raw.contains("/admin/users")) return "Quản lý người dùng";
        if (raw.contains("/admin/categories")) return "Quản lý danh mục";
        if (raw.contains("/admin/logs")) return "Xem nhật ký hoạt động";
        return "Thao tác trên hệ thống";
    }

    private void showConnectionDetailDialog(ApiModels.ClientConnectionDto c) {
        String uname = "guest".equals(c.username) ? "Khách" : "@" + c.username;
        RootDialogHelper.SheetHolder sh = RootDialogHelper.createSheet(
                this,
                "Chi tiết phiên kết nối",
                uname + " · " + c.clientType
        );

        LinearLayout headerRow = horizontalRow();
        boolean isAdm = "ADMIN".equalsIgnoreCase(c.role);
        headerRow.addView(AvatarUtils.makeAdminAvatarView(this, c.avatarUrl, c.username, isAdm ? "#2563EB" : "#059669", 44));
        LinearLayout metaCol = new LinearLayout(this);
        metaCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        mlp.setMarginStart(dp(12));
        metaCol.setLayoutParams(mlp);
        metaCol.addView(makeBold(uname + " (" + c.role + ")", "#0F172A", 15));
        metaCol.addView(makeSub(c.clientType + " · " + c.requestCount + " lượt tương tác", "#475569"));
        headerRow.addView(metaCol);
        sh.body.addView(headerRow);

        sh.body.addView(makeDivider());
        sh.body.addView(RootDialogHelper.makeLabel(this, "HOẠT ĐỘNG GẦN NHẤT"));
        sh.body.addView(makeBold(friendlyActionLabel(c.lastEndpoint), "#0F172A", 14));
        sh.body.addView(makeSub("Trạng thái: " + (c.lastStatus < 400 ? "Thành công" : "Bị từ chối") + " (" + c.lastLatencyMs + "ms)", "#475569"));

        if (!"ADMIN".equalsIgnoreCase(c.role)) {
            sh.body.addView(RootDialogHelper.makeButtonRow(this, "Đóng", "Ngắt & Khóa", sh.dialog::dismiss, () -> {
                sh.dialog.dismiss();
                kickConnection(c.connectionId);
            }));
        } else {
            sh.body.addView(RootDialogHelper.makePrimaryButton(this, "Đóng", v -> sh.dialog.dismiss()));
        }
        sh.dialog.show();
    }

    private void kickConnection(String connId) {
        ApiClient.getService(this).adminKickConnection(connId).enqueue(new Callback<ApiModels.ApiResponse<Object>>() {
            @Override
            public void onResponse(Call<ApiModels.ApiResponse<Object>> call, Response<ApiModels.ApiResponse<Object>> resp) {
                if (resp.isSuccessful()) {
                    AppToast.success(AdminActivity.this, "Đã ngắt phiên & khóa tài khoản");
                    lastConnSig = "";
                    loadOverview();
                    fetchConnections(true);
                } else {
                    AppToast.error(AdminActivity.this, "Không thể ngắt kết nối này");
                }
            }

            @Override
            public void onFailure(Call<ApiModels.ApiResponse<Object>> call, Throwable t) {
                AppToast.error(AdminActivity.this, "Lỗi kết nối Server");
            }
        });
    }

    // ==================== TAB 1: USERS ====================

    private void fetchUsers() {
        ApiClient.getService(this).adminUsers().enqueue(new Callback<ApiModels.ApiResponse<List<ApiModels.AdminUserDto>>>() {
            @Override
            public void onResponse(Call<ApiModels.ApiResponse<List<ApiModels.AdminUserDto>>> call,
                                   Response<ApiModels.ApiResponse<List<ApiModels.AdminUserDto>>> resp) {
                if (!resp.isSuccessful() || resp.body() == null || resp.body().data == null) return;
                usersCache = resp.body().data;
                if (activeTab == 1) renderUsersFromCache();
            }

            @Override
            public void onFailure(Call<ApiModels.ApiResponse<List<ApiModels.AdminUserDto>>> call, Throwable t) {}
        });
    }

    private void renderUsersFromCache() {
        binding.llAdminList.removeAllViews();
        int count = 0;
        for (ApiModels.AdminUserDto u : usersCache) {
            if (!searchQuery.isEmpty()) {
                String hay = (u.username + " " + u.email + " " + u.fullName + " " + u.role + " " + u.status).toLowerCase(Locale.ROOT);
                if (!hay.contains(searchQuery)) continue;
            }
            count++;
            LinearLayout card = makeCleanCard();

            LinearLayout top = horizontalRow();
            boolean isAdm = "ADMIN".equalsIgnoreCase(u.role);
            top.addView(AvatarUtils.makeAdminAvatarView(this, u.avatarUrl, u.username, isAdm ? "#2563EB" : "#3B82F6", 38));

            LinearLayout mid = new LinearLayout(this);
            mid.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            mp.setMarginStart(dp(10));
            mid.setLayoutParams(mp);
            mid.addView(makeBold("@" + u.username + " · " + u.fullName, "#0F172A", 14));
            mid.addView(makeSub(u.email, "#475569"));
            top.addView(mid);

            top.addView(makePill(u.role, isAdm ? "#DBEAFE" : "#F1F5F9", isAdm ? "#1D4ED8" : "#475569"));
            card.addView(top);

            card.addView(makeDivider());

            LinearLayout foot = horizontalRow();
            TextView stats = makeBold(u.walletCount + " ví · " + fmt.format(u.totalBalance) + "đ · " + u.txCount + " GD", "#1E293B", 13);
            stats.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            foot.addView(stats);

            boolean active = "ACTIVE".equalsIgnoreCase(u.status);
            foot.addView(makePill(u.status, active ? "#ECFDF5" : "#FEF2F2", active ? "#047857" : "#DC2626"));
            card.addView(foot);

            card.setOnClickListener(v -> showUserActionsDialog(u));
            binding.llAdminList.addView(card);
        }
        if (count == 0) binding.llAdminList.addView(makeEmptyState("Không tìm thấy tài khoản phù hợp"));
    }

    private void showUserActionsDialog(ApiModels.AdminUserDto u) {
        String toggleStatusLabel = "ACTIVE".equalsIgnoreCase(u.status) ? "Khóa tài khoản" : "Mở khóa tài khoản";
        String toggleRoleLabel = "ADMIN".equalsIgnoreCase(u.role) ? "Hạ quyền xuống USER" : "Cấp quyền ADMIN";
        String[] actions = {toggleStatusLabel, toggleRoleLabel, "Gửi thông báo tới user", "Xóa tài khoản"};

        new AlertDialog.Builder(this)
                .setTitle("@" + u.username + " (" + u.status + ")")
                .setItems(actions, (d, which) -> {
                    if (which == 0) {
                        String next = "ACTIVE".equalsIgnoreCase(u.status) ? "LOCKED" : "ACTIVE";
                        ApiClient.getService(this).adminUpdateStatus(u.id, new ApiModels.AdminStatusRequest(next))
                                .enqueue(simpleReloadCallback("Đã cập nhật trạng thái -> " + next));
                    } else if (which == 1) {
                        String next = "ADMIN".equalsIgnoreCase(u.role) ? "USER" : "ADMIN";
                        ApiClient.getService(this).adminUpdateRole(u.id, new ApiModels.AdminRoleRequest(next))
                                .enqueue(simpleReloadCallback("Đã cập nhật quyền -> " + next));
                    } else if (which == 2) {
                        showSendNotifyDialog(u);
                    } else {
                        ApiClient.getService(this).adminDeleteUser(u.id)
                                .enqueue(simpleReloadCallback("Đã xóa tài khoản @" + u.username));
                    }
                })
                .setNegativeButton("Đóng", null)
                .show();
    }

    private void showSendNotifyDialog(ApiModels.AdminUserDto u) {
        RootDialogHelper.SheetHolder sh = RootDialogHelper.createSheet(
                this,
                "Gửi thông báo tới @" + u.username,
                "Tin nhắn hiển thị trực tiếp trên ứng dụng của người dùng"
        );
        sh.body.addView(RootDialogHelper.makeLabel(this, "TIÊU ĐỀ"));
        EditText etT = RootDialogHelper.makeInput(this, "Tiêu đề thông báo", null, InputType.TYPE_CLASS_TEXT);
        sh.body.addView(etT);
        sh.body.addView(RootDialogHelper.makeLabel(this, "NỘI DUNG"));
        EditText etC = RootDialogHelper.makeInput(this, "Nội dung chi tiết", null, InputType.TYPE_CLASS_TEXT);
        sh.body.addView(etC);

        sh.body.addView(RootDialogHelper.makeButtonRow(this, "Hủy", "Gửi thông báo", sh.dialog::dismiss, () -> {
            sh.dialog.dismiss();
            ApiClient.getService(this)
                    .adminNotifyUser(u.id, new ApiModels.AdminNotifyRequest(etT.getText().toString(), etC.getText().toString()))
                    .enqueue(simpleReloadCallback("Đã gửi thông báo"));
        }));
        sh.dialog.show();
    }

    private void showCreateUserDialog() {
        RootDialogHelper.SheetHolder sh = RootDialogHelper.createSheet(
                this,
                "Tạo tài khoản mới",
                "Khởi tạo tài khoản trực tiếp trên hệ thống"
        );
        sh.body.addView(RootDialogHelper.makeLabel(this, "TÊN ĐĂNG NHẬP"));
        EditText etU = RootDialogHelper.makeInput(this, "nguyenvana", null, InputType.TYPE_CLASS_TEXT);
        sh.body.addView(etU);
        sh.body.addView(RootDialogHelper.makeLabel(this, "EMAIL"));
        EditText etE = RootDialogHelper.makeInput(this, "vana@mywallet.vn", null, InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        sh.body.addView(etE);
        sh.body.addView(RootDialogHelper.makeLabel(this, "HỌ TÊN"));
        EditText etF = RootDialogHelper.makeInput(this, "Nguyễn Văn A", null, InputType.TYPE_CLASS_TEXT);
        sh.body.addView(etF);
        sh.body.addView(RootDialogHelper.makeLabel(this, "MẬT KHẨU (>= 6 KÝ TỰ)"));
        EditText etP = RootDialogHelper.makeInput(this, "Nhập mật khẩu", null, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        sh.body.addView(etP);

        sh.body.addView(RootDialogHelper.makeLabel(this, "VAI TRÒ"));
        final String[] selRole = {"USER"};
        LinearLayout rRow = new LinearLayout(this);
        rRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout pUser = RootDialogHelper.makeChoicePill(this, "Thành viên", true);
        pUser.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp1.setMarginEnd(dp(8));
        pUser.setLayoutParams(lp1);
        LinearLayout pAdm = RootDialogHelper.makeChoicePill(this, "Quản trị viên", false);
        pAdm.setGravity(Gravity.CENTER);
        pAdm.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        pUser.setOnClickListener(v -> {
            selRole[0] = "USER";
            RootDialogHelper.styleChoicePill(this, pUser, true);
            RootDialogHelper.styleChoicePill(this, pAdm, false);
        });
        pAdm.setOnClickListener(v -> {
            selRole[0] = "ADMIN";
            RootDialogHelper.styleChoicePill(this, pUser, false);
            RootDialogHelper.styleChoicePill(this, pAdm, true);
        });
        rRow.addView(pUser);
        rRow.addView(pAdm);
        sh.body.addView(rRow);

        sh.body.addView(RootDialogHelper.makeButtonRow(this, "Hủy", "Tạo tài khoản", sh.dialog::dismiss, () -> {
            sh.dialog.dismiss();
            ApiClient.getService(this).adminCreateUser(
                    new ApiModels.AdminCreateUserRequest(
                            etU.getText().toString().trim(),
                            etE.getText().toString().trim(),
                            etP.getText().toString(),
                            etF.getText().toString().trim(),
                            selRole[0]
                    )).enqueue(simpleReloadCallback("Đã tạo tài khoản mới"));
        }));
        sh.dialog.show();
    }

    // ==================== TAB 2: CATEGORIES ====================

    private void fetchCategories() {
        ApiClient.getService(this).adminCategories().enqueue(new Callback<ApiModels.ApiResponse<List<ApiModels.AdminCategoryDto>>>() {
            @Override
            public void onResponse(Call<ApiModels.ApiResponse<List<ApiModels.AdminCategoryDto>>> call,
                                   Response<ApiModels.ApiResponse<List<ApiModels.AdminCategoryDto>>> resp) {
                if (!resp.isSuccessful() || resp.body() == null || resp.body().data == null) return;
                catsCache = resp.body().data;
                if (activeTab == 2) renderCategoriesFromCache();
            }

            @Override
            public void onFailure(Call<ApiModels.ApiResponse<List<ApiModels.AdminCategoryDto>>> call, Throwable t) {}
        });
    }

    private void renderCategoriesFromCache() {
        binding.llAdminList.removeAllViews();
        int count = 0;
        for (ApiModels.AdminCategoryDto c : catsCache) {
            if (!searchQuery.isEmpty()) {
                String hay = (c.name + " " + c.ownerUsername + " " + c.type + " " + c.iconKey).toLowerCase(Locale.ROOT);
                if (!hay.contains(searchQuery)) continue;
            }
            count++;
            LinearLayout card = makeCleanCard();
            LinearLayout row = horizontalRow();

            View dot = new View(this);
            dot.setLayoutParams(new LinearLayout.LayoutParams(dp(18), dp(18)));
            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.OVAL);
            try { gd.setColor(Color.parseColor(c.colorHex)); } catch (Exception e) { gd.setColor(Color.parseColor("#3B82F6")); }
            dot.setBackground(gd);
            row.addView(dot);

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            ilp.setMarginStart(dp(12));
            info.setLayoutParams(ilp);
            info.addView(makeBold("#" + c.id + " · " + c.name, "#0F172A", 14));
            String owner = c.isSystem ? "Hệ thống chung" : ("User @" + c.ownerUsername);
            info.addView(makeSub(owner + " · " + c.iconKey, "#475569"));
            row.addView(info);

            boolean isInc = "INCOME".equalsIgnoreCase(c.type);
            row.addView(makePill(isInc ? "Thu nhập" : "Chi tiêu",
                    isInc ? "#ECFDF5" : "#FEF2F2", isInc ? "#047857" : "#DC2626"));
            card.addView(row);
            card.setOnClickListener(v -> showCategoryDialog(c));
            binding.llAdminList.addView(card);
        }
        if (count == 0) binding.llAdminList.addView(makeEmptyState("Không tìm thấy danh mục phù hợp"));
    }

    private void showCategoryDialog(ApiModels.AdminCategoryDto existing) {
        RootDialogHelper.SheetHolder sh = RootDialogHelper.createSheet(
                this,
                existing == null ? "Thêm danh mục mới" : "Sửa danh mục #" + existing.id,
                "Cấu hình tên, phân loại và màu sắc hiển thị"
        );
        sh.body.addView(RootDialogHelper.makeLabel(this, "TÊN DANH MỤC"));
        EditText etN = RootDialogHelper.makeInput(this, "Tên danh mục", existing != null ? existing.name : null, InputType.TYPE_CLASS_TEXT);
        sh.body.addView(etN);

        sh.body.addView(RootDialogHelper.makeLabel(this, "PHÂN LOẠI"));
        final String[] selType = {existing != null && "INCOME".equalsIgnoreCase(existing.type) ? "INCOME" : "EXPENSE"};
        LinearLayout tRow = new LinearLayout(this);
        tRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout pExp = RootDialogHelper.makeChoicePill(this, "Chi tiêu", "EXPENSE".equals(selType[0]));
        pExp.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp1.setMarginEnd(dp(8));
        pExp.setLayoutParams(lp1);
        LinearLayout pInc = RootDialogHelper.makeChoicePill(this, "Thu nhập", "INCOME".equals(selType[0]));
        pInc.setGravity(Gravity.CENTER);
        pInc.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        pExp.setOnClickListener(v -> {
            selType[0] = "EXPENSE";
            RootDialogHelper.styleChoicePill(this, pExp, true);
            RootDialogHelper.styleChoicePill(this, pInc, false);
        });
        pInc.setOnClickListener(v -> {
            selType[0] = "INCOME";
            RootDialogHelper.styleChoicePill(this, pExp, false);
            RootDialogHelper.styleChoicePill(this, pInc, true);
        });
        tRow.addView(pExp);
        tRow.addView(pInc);
        sh.body.addView(tRow);

        sh.body.addView(RootDialogHelper.makeLabel(this, "MÃ MÀU HIỂN THỊ"));
        EditText etColor = RootDialogHelper.makeInput(this, "#3B82F6", existing != null ? existing.colorHex : "#3B82F6", InputType.TYPE_CLASS_TEXT);
        sh.body.addView(etColor);

        CheckBox chkSys = new CheckBox(this);
        chkSys.setText("Áp dụng chung toàn hệ thống");
        chkSys.setTextColor(Color.parseColor("#334155"));
        chkSys.setChecked(existing == null || existing.isSystem);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cLp.topMargin = dp(8);
        chkSys.setLayoutParams(cLp);
        sh.body.addView(chkSys);

        sh.body.addView(RootDialogHelper.makeButtonRow(this, existing != null ? "Xóa" : "Hủy", "Lưu danh mục", () -> {
            sh.dialog.dismiss();
            if (existing != null) {
                ApiClient.getService(this)
                        .adminDeleteCategory(existing.id)
                        .enqueue(simpleReloadCallback("Đã xóa danh mục"));
            }
        }, () -> {
            sh.dialog.dismiss();
            ApiModels.AdminCategoryUpsertRequest req = new ApiModels.AdminCategoryUpsertRequest(
                    etN.getText().toString().trim(),
                    selType[0],
                    existing != null ? existing.iconKey : "more",
                    etColor.getText().toString().trim(),
                    chkSys.isChecked()
            );
            if (existing == null) {
                ApiClient.getService(this).adminCreateCategory(req)
                        .enqueue(simpleReloadCallback("Đã thêm danh mục"));
            } else {
                ApiClient.getService(this).adminUpdateCategory(existing.id, req)
                        .enqueue(simpleReloadCallback("Đã cập nhật danh mục"));
            }
        }));
        sh.dialog.show();
    }

    // ==================== TAB 3: ULTRA-CLEAR LOG CARDS ====================

    private void fetchLogs(boolean force) {
        ApiClient.getService(this).adminLogs().enqueue(new Callback<ApiModels.ApiResponse<List<ApiModels.ServerLogEntryDto>>>() {
            @Override
            public void onResponse(Call<ApiModels.ApiResponse<List<ApiModels.ServerLogEntryDto>>> call,
                                   Response<ApiModels.ApiResponse<List<ApiModels.ServerLogEntryDto>>> resp) {
                if (!resp.isSuccessful() || resp.body() == null || resp.body().data == null) return;
                List<ApiModels.ServerLogEntryDto> list = resp.body().data;
                String sig = list.isEmpty() ? "empty" : (list.get(0).seq + ":" + list.size());
                if (!force && sig.equals(lastLogSig)) return;
                lastLogSig = sig;
                logsCache = list;
                if (activeTab == 3) renderLogsFromCache();
            }

            @Override
            public void onFailure(Call<ApiModels.ApiResponse<List<ApiModels.ServerLogEntryDto>>> call, Throwable t) {}
        });
    }

    private void renderLogsFromCache() {
        binding.llAdminList.removeAllViews();
        LayoutInflater inf = LayoutInflater.from(this);
        int shown = 0;

        for (ApiModels.ServerLogEntryDto e : logsCache) {
            boolean isSys = "SYS".equals(e.kind);
            if ("APP".equals(logFilterMode) && !"APP".equals(e.clientGroup)) continue;
            if ("WEB".equals(logFilterMode) && !"WEB".equals(e.clientGroup)) continue;
            if ("ACCESS".equals(logFilterMode) && !"ACCESS".equals(e.logCategory)) continue;
            if ("ACTION".equals(logFilterMode) && !"ACTION".equals(e.logCategory)) continue;
            if ("SYS".equals(logFilterMode) && !isSys) continue;
            if (!searchQuery.isEmpty()) {
                String hay = (e.timestamp + " " + e.actionLabel + " " + e.username + " " + e.clientType + " " + e.source + " " + e.message).toLowerCase(Locale.ROOT);
                if (!hay.contains(searchQuery)) continue;
            }

            ItemAdminLogBinding row = ItemAdminLogBinding.inflate(inf, binding.llAdminList, false);

            String chanLabel = isSys ? "Hệ thống"
                    : ("APP".equals(e.clientGroup) ? "App Mobile"
                    : ("WEB".equals(e.clientGroup) ? "Trên Web" : (e.clientType != null ? e.clientType : "Khác")));
            row.tvLogMethodBadge.setText(chanLabel);
            applyChannelColors(row.tvLogMethodBadge, isSys ? "SYS" : e.clientGroup);

            String shortTs = (e.timestamp != null && e.timestamp.length() >= 8) ? e.timestamp.substring(0, 8) : e.timestamp;
            row.tvLogTimestamp.setText(shortTs);

            if (!isSys && e.httpStatus != null) {
                boolean err = e.httpStatus >= 400;
                row.tvLogStatusBadge.setText((err ? "Từ chối" : "Thành công") + " · " + (e.latencyMs != null ? e.latencyMs : 1) + "ms");
                applyStatusColors(row.tvLogStatusBadge, err);
                row.tvLogPrimary.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                row.tvLogPrimary.setText(e.actionLabel != null ? e.actionLabel : e.message);
                String catTxt = "ACTION".equals(e.logCategory) ? "Thao tác" : "Truy cập";
                String actor = "guest".equals(e.username) ? "Khách" : ("@" + (e.username != null ? e.username : "guest"));
                row.tvLogSource.setText(catTxt + " · " + actor + " · " + (e.clientType != null ? e.clientType : ""));
            } else {
                boolean err = "ERROR".equals(e.level) || "WARN".equals(e.level);
                row.tvLogStatusBadge.setText(err ? "Cảnh báo" : "Máy chủ");
                applyStatusColors(row.tvLogStatusBadge, err);
                row.tvLogPrimary.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                row.tvLogPrimary.setText(e.message);
                row.tvLogSource.setText("Hệ thống · " + e.source);
            }

            if (isSys) {
                row.ivLogAvatar.setVisibility(View.GONE);
                row.tvLogAvatarInitial.setVisibility(View.VISIBLE);
                row.tvLogAvatarInitial.setText("S");
            } else {
                android.graphics.Bitmap avaBmp = AvatarUtils.decodeAvatarBitmap(this, e.avatarUrl);
                if (avaBmp != null) {
                    row.ivLogAvatar.setImageBitmap(avaBmp);
                    row.ivLogAvatar.setVisibility(View.VISIBLE);
                    row.tvLogAvatarInitial.setVisibility(View.GONE);
                } else {
                    row.ivLogAvatar.setVisibility(View.GONE);
                    row.tvLogAvatarInitial.setVisibility(View.VISIBLE);
                    String un = e.username != null ? e.username.trim() : "K";
                    row.tvLogAvatarInitial.setText("guest".equalsIgnoreCase(un) ? "K" : un.substring(0, 1).toUpperCase(Locale.ROOT));
                }
            }

            row.getRoot().setOnClickListener(v -> {
                String actorName = isSys ? "Hệ thống tự động" : ("guest".equals(e.username) ? "Khách" : "@" + e.username);
                RootDialogHelper.SheetHolder sh = RootDialogHelper.createSheet(
                        AdminActivity.this,
                        "Chi tiết hoạt động #" + e.seq,
                        e.timestamp + " · " + chanLabel
                );
                if (!isSys) {
                    LinearLayout actorRow = horizontalRow();
                    actorRow.addView(AvatarUtils.makeAdminAvatarView(AdminActivity.this, e.avatarUrl, e.username, "#3B82F6", 42));
                    LinearLayout infoCol = new LinearLayout(AdminActivity.this);
                    infoCol.setOrientation(LinearLayout.VERTICAL);
                    LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    icLp.setMarginStart(dp(12));
                    infoCol.setLayoutParams(icLp);
                    infoCol.addView(makeBold(actorName, "#0F172A", 14.5f));
                    infoCol.addView(makeSub(e.clientType != null ? e.clientType : chanLabel, "#475569"));
                    actorRow.addView(infoCol);
                    sh.body.addView(actorRow);
                    sh.body.addView(makeDivider());
                }
                sh.body.addView(RootDialogHelper.makeLabel(AdminActivity.this, "NỘI DUNG GHI NHẬN"));
                sh.body.addView(makeBold(e.actionLabel != null ? e.actionLabel : e.message, "#0F172A", 14));
                if (e.message != null && !e.message.equals(e.actionLabel)) {
                    sh.body.addView(makeSub(e.message, "#475569"));
                }
                sh.body.addView(RootDialogHelper.makePrimaryButton(AdminActivity.this, "Đóng", btn -> sh.dialog.dismiss()));
                sh.dialog.show();
            });

            binding.llAdminList.addView(row.getRoot());
            shown++;
            if (shown >= 60) break;
        }

        if (shown == 0) {
            binding.llAdminList.addView(makeEmptyState("Không có nhật ký phù hợp bộ lọc"));
        }
    }

    private void applyChannelColors(TextView tv, String group) {
        String bg = "#F1F5F9", fg = "#475569";
        if ("APP".equals(group)) { bg = "#ECFDF5"; fg = "#047857"; }
        else if ("WEB".equals(group)) { bg = "#D0EAFB"; fg = "#1D4ED8"; }

        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(bg));
        gd.setCornerRadius(dp(99));
        tv.setBackground(gd);
        tv.setTextColor(Color.parseColor(fg));
    }

    private void applyStatusColors(TextView tv, boolean isError) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(isError ? "#FEF2F2" : "#ECFDF5"));
        gd.setCornerRadius(dp(99));
        tv.setBackground(gd);
        tv.setTextColor(Color.parseColor(isError ? "#DC2626" : "#047857"));
    }

    private void clearLogs() {
        ApiClient.getService(this).adminClearLogs().enqueue(simpleReloadCallback("Đã xóa Log Server"));
    }

    // ==================== UI HELPERS ====================

    private <T> Callback<ApiModels.ApiResponse<T>> simpleReloadCallback(String successMsg) {
        return new Callback<ApiModels.ApiResponse<T>>() {
            @Override
            public void onResponse(Call<ApiModels.ApiResponse<T>> call, Response<ApiModels.ApiResponse<T>> resp) {
                if (resp.isSuccessful()) {
                    AppToast.success(AdminActivity.this, successMsg);
                    lastConnSig = "";
                    lastLogSig = "";
                    loadOverview();
                    loadActiveTabData(true);
                } else {
                    AppToast.error(AdminActivity.this, "Thao tác không hợp lệ (" + resp.code() + ")");
                }
            }

            @Override
            public void onFailure(Call<ApiModels.ApiResponse<T>> call, Throwable t) {
                AppToast.error(AdminActivity.this, "Lỗi kết nối Server");
            }
        };
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private LinearLayout horizontalRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private LinearLayout makeCleanCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_summary_card);
        int p = dp(14);
        card.setPadding(p, dp(12), p, dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        card.setLayoutParams(lp);
        return card;
    }

    private View makeDivider() {
        View v = new View(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        lp.topMargin = dp(9);
        lp.bottomMargin = dp(9);
        v.setLayoutParams(lp);
        v.setBackgroundColor(Color.parseColor("#EDF3FA"));
        return v;
    }

    private TextView makeAvatarCircle(String name, String bgHex) {
        String ch = (name != null && !name.isEmpty()) ? name.substring(0, 1).toUpperCase(Locale.ROOT) : "U";
        TextView av = new TextView(this);
        av.setText(ch);
        av.setTextColor(Color.WHITE);
        av.setTextSize(14);
        av.setTypeface(null, Typeface.BOLD);
        av.setGravity(Gravity.CENTER);
        av.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(Color.parseColor(bgHex));
        av.setBackground(gd);
        return av;
    }

    private TextView makePill(String text, String bgHex, String fgHex) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor(fgHex));
        tv.setTextSize(11);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setMaxLines(1);
        tv.setPadding(dp(10), dp(4), dp(10), dp(4));
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(bgHex));
        gd.setCornerRadius(dp(99));
        tv.setBackground(gd);
        return tv;
    }

    private TextView makeBold(String text, String colorHex, float sp) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor(colorHex));
        tv.setTextSize(sp);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return tv;
    }

    private TextView makeSub(String text, String colorHex) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor(colorHex));
        tv.setTextSize(12);
        return tv;
    }

    private TextView makeEmptyState(String msg) {
        TextView tv = new TextView(this);
        tv.setText(msg);
        tv.setTextColor(Color.parseColor("#475569"));
        tv.setTextSize(13.5f);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(16), dp(36), dp(16), dp(36));
        return tv;
    }

    private LinearLayout dialogBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 20, 48, 8);
        return box;
    }
}
