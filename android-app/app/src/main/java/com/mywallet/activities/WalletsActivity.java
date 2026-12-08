package com.mywallet.activities;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsetsController;
import android.view.animation.PathInterpolator;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.mywallet.R;
import com.mywallet.databinding.ActivityWalletsBinding;
import com.mywallet.databinding.ItemBudgetCardBinding;
import com.mywallet.databinding.ItemWalletCardBinding;
import com.mywallet.models.TransactionModel;
import com.mywallet.network.ApiClient;
import com.mywallet.network.ApiModels;
import com.mywallet.repositories.TransactionRepository;
import com.mywallet.utils.AppToast;
import com.mywallet.utils.BottomNavHelper;
import com.mywallet.utils.MoneyAnimator;
import com.mywallet.utils.RootDialogHelper;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Tab 4: Quản lý Ví tiền & Ngân sách chi tiêu (Root Pastel Light, đồng bộ MySQL + SQLite).
 */
public class WalletsActivity extends AppCompatActivity {

    private ActivityWalletsBinding binding;
    private final PathInterpolator liquidEase = new PathInterpolator(0.22f, 1f, 0.36f, 1f);
    private final List<ApiModels.WalletDto> wallets = new ArrayList<>();
    private final List<ApiModels.BudgetDto> budgets = new ArrayList<>();
    private final DecimalFormat fmt = new DecimalFormat("#,###");

    private boolean isBudgetTab = false;
    private float touchDownX, touchDownY;
    private long touchDownTime;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityWalletsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        configureSystemBarsLight();
        setupBottomNav();
        setupListeners();

        binding.getRoot().post(() -> positionSegmentPill(false));
        loadAllData();
    }

    @Override
    protected void onResume() {
        super.onResume();
        setupBottomNav();
        loadAllData();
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

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_DOWN) {
            touchDownX = ev.getRawX();
            touchDownY = ev.getRawY();
            touchDownTime = System.currentTimeMillis();
        } else if (ev.getAction() == MotionEvent.ACTION_UP) {
            float dx = ev.getRawX() - touchDownX;
            float dy = ev.getRawY() - touchDownY;
            long dt = System.currentTimeMillis() - touchDownTime;
            float thresholdPx = 75f * getResources().getDisplayMetrics().density;
            if (dt < 500 && Math.abs(dx) > thresholdPx && Math.abs(dx) > Math.abs(dy) * 1.45f) {
                MotionEvent cancel = MotionEvent.obtain(ev);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
                if (dx < 0) {
                    BottomNavHelper.navigateToTab(this, 3, 4);
                } else {
                    BottomNavHelper.navigateToTab(this, 3, 2);
                }
                return true;
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    private void setupBottomNav() {
        BottomNavHelper.setupNavBar(
                this,
                3,
                binding.viewBottomNavPillWallets,
                new View[]{binding.navHome, binding.navAnalytics, binding.navReceipt, binding.navCard, binding.navProfile},
                new android.widget.ImageView[]{binding.ivNavHome, binding.ivNavAnalytics, binding.ivNavReceipt, binding.ivNavCard, binding.ivNavUser}
        );
    }

    private void setupListeners() {
        binding.tabMyWallets.setOnClickListener(v -> switchSegment(false));
        binding.tabBudgets.setOnClickListener(v -> switchSegment(true));
        binding.btnAddWallet.setOnClickListener(v -> showCreateWalletDialog());
        binding.btnTransferMoney.setOnClickListener(v -> showTransferDialog());
        binding.btnAddBudget.setOnClickListener(v -> showAddBudgetDialog());
    }

    private void switchSegment(boolean showBudgets) {
        if (isBudgetTab == showBudgets) return;
        isBudgetTab = showBudgets;
        positionSegmentPill(true);

        binding.tabMyWallets.setTextColor(getColor(showBudgets ? R.color.text_secondary : R.color.white));
        binding.tabBudgets.setTextColor(getColor(showBudgets ? R.color.white : R.color.text_secondary));

        binding.sectionWallets.setVisibility(showBudgets ? View.GONE : View.VISIBLE);
        binding.sectionBudgets.setVisibility(showBudgets ? View.VISIBLE : View.GONE);
    }

    private void positionSegmentPill(boolean animate) {
        int w = binding.flWalletBudgetSegment.getWidth();
        if (w <= 0) return;
        int pad = binding.flWalletBudgetSegment.getPaddingLeft();
        int tabW = (w - pad * 2) / 2;
        ViewGroup.LayoutParams lp = binding.viewWalletBudgetPill.getLayoutParams();
        lp.width = tabW;
        binding.viewWalletBudgetPill.setLayoutParams(lp);

        float targetX = isBudgetTab ? tabW : 0f;
        if (animate) {
            binding.viewWalletBudgetPill.animate()
                    .translationX(targetX)
                    .setDuration(280)
                    .setInterpolator(liquidEase)
                    .start();
        } else {
            binding.viewWalletBudgetPill.setTranslationX(targetX);
        }
    }

    private void loadAllData() {
        computeOfflineSummaryAndFallback();
        fetchWalletsFromServer();
        fetchBudgetsFromServer();
    }

    private void computeOfflineSummaryAndFallback() {
        List<TransactionModel> all = TransactionRepository.getInstance(this).getAllTransactions();
        long totalInc = 0, totalExp = 0;
        Map<String, Long> localBal = new LinkedHashMap<>();
        localBal.put("Wallet", 0L);
        localBal.put("Bank", 0L);

        for (TransactionModel tx : all) {
            long a = tx.getAmount();
            if (a >= 0) totalInc += a;
            else totalExp += Math.abs(a);
            String w = tx.getWallet() != null ? tx.getWallet() : "Wallet";
            localBal.put(w, localBal.getOrDefault(w, 0L) + a);
        }

        MoneyAnimator.animateAmount(binding.tvTotalIncomeWallets, totalInc, "", "đ", 400);
        MoneyAnimator.animateAmount(binding.tvTotalExpenseWallets, totalExp, "", "đ", 400);

        if (wallets.isEmpty()) {
            List<ApiModels.WalletDto> fallback = new ArrayList<>();
            for (Map.Entry<String, Long> e : localBal.entrySet()) {
                ApiModels.WalletDto dto = new ApiModels.WalletDto();
                dto.name = e.getKey();
                dto.walletType = "Bank".equalsIgnoreCase(e.getKey()) ? "BANK" : "CASH";
                dto.balance = e.getValue();
                dto.currencyCode = "VND";
                fallback.add(dto);
            }
            wallets.clear();
            wallets.addAll(fallback);
            renderWalletsList();
        }
        renderBudgetsList();
    }

    private void fetchWalletsFromServer() {
        com.mywallet.network.TcpSocketClient.sendCommandAsync(this, "GET_WALLETS", null, tcpRes -> {
            if (tcpRes.connected && tcpRes.success && tcpRes.data instanceof org.json.JSONArray) {
                java.lang.reflect.Type listType = new com.google.gson.reflect.TypeToken<List<ApiModels.WalletDto>>() {}.getType();
                List<ApiModels.WalletDto> list = new com.google.gson.Gson().fromJson(tcpRes.data.toString(), listType);
                if (list != null) {
                    wallets.clear();
                    wallets.addAll(list);
                    renderWalletsList();
                    return;
                }
            }
            if (!tcpRes.connected) {
                ApiClient.getService(this).getWallets().enqueue(new Callback<ApiModels.ApiResponse<List<ApiModels.WalletDto>>>() {
                    @Override
                    public void onResponse(Call<ApiModels.ApiResponse<List<ApiModels.WalletDto>>> call,
                                           Response<ApiModels.ApiResponse<List<ApiModels.WalletDto>>> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().data != null) {
                            wallets.clear();
                            wallets.addAll(response.body().data);
                            renderWalletsList();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiModels.ApiResponse<List<ApiModels.WalletDto>>> call, Throwable t) {
                    }
                });
            }
        });
    }

    private void fetchBudgetsFromServer() {
        ApiClient.getService(this).getBudgets().enqueue(new Callback<ApiModels.ApiResponse<List<ApiModels.BudgetDto>>>() {
            @Override
            public void onResponse(Call<ApiModels.ApiResponse<List<ApiModels.BudgetDto>>> call,
                                   Response<ApiModels.ApiResponse<List<ApiModels.BudgetDto>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().data != null) {
                    budgets.clear();
                    budgets.addAll(response.body().data);
                    renderBudgetsList();
                }
            }

            @Override
            public void onFailure(Call<ApiModels.ApiResponse<List<ApiModels.BudgetDto>>> call, Throwable t) {
            }
        });
    }

    private void renderWalletsList() {
        binding.llWalletsContainer.removeAllViews();
        long netTotal = 0L;
        LayoutInflater inf = LayoutInflater.from(this);

        for (ApiModels.WalletDto w : wallets) {
            netTotal += w.balance;
            ItemWalletCardBinding card = ItemWalletCardBinding.inflate(inf, binding.llWalletsContainer, false);
            card.tvWalletItemName.setText(w.name);
            String typeLabel = "BANK".equalsIgnoreCase(w.walletType) ? "Ngân hàng"
                    : ("EWALLET".equalsIgnoreCase(w.walletType) ? "Ví điện tử" : "Tiền mặt");
            card.tvWalletItemMeta.setText(typeLabel + " · " + (w.currencyCode != null ? w.currencyCode : "VND"));

            MoneyAnimator.animateSignedAmount(card.tvWalletItemBalance, w.balance, 360);
            card.tvWalletItemBalance.setTextColor(w.balance >= 0 ? Color.parseColor("#0F172A") : Color.parseColor("#E11D48"));

            int badgeColor = "BANK".equalsIgnoreCase(w.walletType) ? Color.parseColor("#3B82F6")
                    : ("EWALLET".equalsIgnoreCase(w.walletType) ? Color.parseColor("#8B5CF6") : Color.parseColor("#10B981"));
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(badgeColor);
            card.flWalletIconBg.setBackground(bg);

            binding.llWalletsContainer.addView(card.getRoot());
        }

        MoneyAnimator.animateSignedAmount(binding.tvNetBalance, netTotal, 450);
    }

    private void renderBudgetsList() {
        binding.llBudgetsContainer.removeAllViews();
        if (budgets.isEmpty()) {
            android.widget.TextView empty = new android.widget.TextView(this);
            empty.setText("Chưa có ngân sách nào. Bấm nút phía trên để đặt hạn mức!");
            empty.setTextColor(Color.parseColor("#64748B"));
            empty.setTextSize(13.5f);
            empty.setPadding(8, 16, 8, 16);
            binding.llBudgetsContainer.addView(empty);
            return;
        }

        // Compute current month spending per category from real DB transactions
        Calendar now = Calendar.getInstance();
        SimpleDateFormat ym = new SimpleDateFormat("yyyy-MM", Locale.US);
        String thisMonthPrefix = ym.format(now.getTime());
        Map<String, Long> spentByCat = new LinkedHashMap<>();
        for (TransactionModel tx : TransactionRepository.getInstance(this).getAllTransactions()) {
            if (tx.getAmount() < 0 && tx.getDate() != null && tx.getDate().startsWith(thisMonthPrefix)) {
                String c = tx.getCategory() != null ? tx.getCategory() : "Khác";
                spentByCat.put(c.toLowerCase(Locale.ROOT), spentByCat.getOrDefault(c.toLowerCase(Locale.ROOT), 0L) + Math.abs(tx.getAmount()));
            }
        }

        LayoutInflater inf = LayoutInflater.from(this);
        for (ApiModels.BudgetDto b : budgets) {
            ItemBudgetCardBinding card = ItemBudgetCardBinding.inflate(inf, binding.llBudgetsContainer, false);
            card.tvBudgetCatName.setText(b.categoryName);

            long spent = spentByCat.getOrDefault(b.categoryName.toLowerCase(Locale.ROOT), 0L);
            int pct = b.limitAmount > 0 ? (int) Math.min(999, Math.round((double) spent / b.limitAmount * 100.0)) : 0;

            card.tvBudgetSpentMeta.setText("Đã chi " + fmt.format(spent) + "đ / " + fmt.format(b.limitAmount) + "đ");
            card.tvBudgetPct.setText(pct + "%");

            int progColor = pct >= 100 ? Color.parseColor("#EF4444")
                    : (pct >= 75 ? Color.parseColor("#F59E0B") : Color.parseColor("#3B82F6"));
            card.tvBudgetPct.setTextColor(progColor);
            card.pbBudgetProgress.setProgress(Math.min(100, pct));
            card.pbBudgetProgress.setProgressTintList(ColorStateList.valueOf(progColor));

            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            try {
                circle.setColor(Color.parseColor(b.colorHex != null ? b.colorHex : "#3B82F6"));
            } catch (Exception e) {
                circle.setColor(Color.parseColor("#3B82F6"));
            }
            card.flBudgetCatBg.setBackground(circle);

            card.getRoot().setOnLongClickListener(v -> {
                RootDialogHelper.SheetHolder sh = RootDialogHelper.createSheet(
                        this,
                        "Xóa ngân sách?",
                        "Hạn mức cho '" + b.categoryName + "' sẽ bị gỡ khỏi danh sách"
                );
                sh.body.addView(RootDialogHelper.makeButtonRow(this, "Giữ lại", "Xóa ngân sách", sh.dialog::dismiss, () -> {
                    sh.dialog.dismiss();
                    deleteBudget(b.id);
                }));
                sh.dialog.show();
                return true;
            });

            binding.llBudgetsContainer.addView(card.getRoot());
        }
    }

    private void showCreateWalletDialog() {
        RootDialogHelper.SheetHolder sh = RootDialogHelper.createSheet(
                this,
                "Thêm ví mới",
                "Quản lý tiền mặt, tài khoản ngân hàng hoặc ví điện tử"
        );

        sh.body.addView(RootDialogHelper.makeLabel(this, "LOẠI VÍ"));
        String[] typeLabels = {"Tiền mặt", "Ngân hàng", "Ví điện tử"};
        String[] typeCodes = {"CASH", "BANK", "EWALLET"};
        final int[] selIdx = {0};

        LinearLayout typeRow = new LinearLayout(this);
        typeRow.setOrientation(LinearLayout.HORIZONTAL);
        List<LinearLayout> typePills = new ArrayList<>();
        for (int i = 0; i < typeLabels.length; i++) {
            LinearLayout pill = RootDialogHelper.makeChoicePill(this, typeLabels[i], i == 0);
            pill.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < typeLabels.length - 1) lp.setMarginEnd(RootDialogHelper.dp(this, 8));
            pill.setLayoutParams(lp);
            typePills.add(pill);
            typeRow.addView(pill);
            final int idx = i;
            pill.setOnClickListener(v -> {
                selIdx[0] = idx;
                for (int j = 0; j < typePills.size(); j++) {
                    RootDialogHelper.styleChoicePill(this, typePills.get(j), j == idx);
                }
            });
        }
        sh.body.addView(typeRow);

        sh.body.addView(RootDialogHelper.makeLabel(this, "TÊN VÍ"));
        EditText etName = RootDialogHelper.makeInput(this, "Ví dụ: Ví MoMo, Techcombank...", null, InputType.TYPE_CLASS_TEXT);
        sh.body.addView(etName);

        sh.body.addView(RootDialogHelper.makeLabel(this, "SỐ DƯ BAN ĐẦU (VNĐ)"));
        EditText etBal = RootDialogHelper.makeInput(this, "Ví dụ: 500000", null, InputType.TYPE_CLASS_NUMBER);
        sh.body.addView(etBal);

        sh.body.addView(RootDialogHelper.makeButtonRow(this, "Hủy", "Tạo ví mới", sh.dialog::dismiss, () -> {
            String name = etName.getText().toString().trim();
            if (name.isEmpty()) {
                AppToast.info(this, "Vui lòng nhập tên ví!");
                return;
            }
            long bal = 0L;
            try {
                String raw = etBal.getText().toString().trim();
                if (!raw.isEmpty()) bal = Long.parseLong(raw);
            } catch (Exception ignored) {}
            String type = typeCodes[selIdx[0]];
            sh.dialog.dismiss();

            ApiClient.getService(this)
                    .createWallet(new ApiModels.CreateWalletRequest(name, type, bal, "VND"))
                    .enqueue(new Callback<ApiModels.ApiResponse<ApiModels.WalletDto>>() {
                        @Override
                        public void onResponse(Call<ApiModels.ApiResponse<ApiModels.WalletDto>> call,
                                               Response<ApiModels.ApiResponse<ApiModels.WalletDto>> response) {
                            if (response.isSuccessful()) {
                                AppToast.success(WalletsActivity.this, "Đã tạo ví " + name + "!");
                                fetchWalletsFromServer();
                            } else {
                                AppToast.error(WalletsActivity.this,
                                        ApiClient.extractErrorMessage(response, "Không tạo được ví"));
                            }
                        }

                        @Override
                        public void onFailure(Call<ApiModels.ApiResponse<ApiModels.WalletDto>> call, Throwable t) {
                            AppToast.error(WalletsActivity.this, "Không kết nối được server!");
                        }
                    });
        }));
        sh.dialog.show();
    }

    private void showTransferDialog() {
        if (wallets.size() < 2) {
            AppToast.info(this, "Cần ít nhất 2 ví để chuyển tiền!");
            return;
        }
        RootDialogHelper.SheetHolder sh = RootDialogHelper.createSheet(
                this,
                "Chuyển tiền giữa các ví",
                "Số dư được cập nhật tự động giữa các ví của bạn"
        );

        final int[] fromIdx = {0};
        final int[] toIdx = {1};

        sh.body.addView(RootDialogHelper.makeLabel(this, "CHUYỂN TỪ VÍ"));
        LinearLayout fromRow = new LinearLayout(this);
        fromRow.setOrientation(LinearLayout.HORIZONTAL);
        List<LinearLayout> fromPills = new ArrayList<>();
        sh.body.addView(fromRow);

        sh.body.addView(RootDialogHelper.makeLabel(this, "ĐẾN VÍ NHẬN"));
        LinearLayout toRow = new LinearLayout(this);
        toRow.setOrientation(LinearLayout.HORIZONTAL);
        List<LinearLayout> toPills = new ArrayList<>();
        sh.body.addView(toRow);

        for (int i = 0; i < wallets.size(); i++) {
            ApiModels.WalletDto wDto = wallets.get(i);
            String balLabel = fmt.format(wDto.balance) + "đ";

            LinearLayout fPill = RootDialogHelper.makeChoicePill(this, wDto.name, i == fromIdx[0]);
            TextView fSub = new TextView(this);
            fSub.setText(balLabel);
            fSub.setTextSize(11.5f);
            fSub.setTextColor(i == fromIdx[0] ? Color.WHITE : Color.parseColor("#64748B"));
            fPill.addView(fSub);
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < wallets.size() - 1) flp.setMarginEnd(RootDialogHelper.dp(this, 8));
            fPill.setLayoutParams(flp);
            fromPills.add(fPill);
            fromRow.addView(fPill);

            LinearLayout tPill = RootDialogHelper.makeChoicePill(this, wDto.name, i == toIdx[0]);
            TextView tSub = new TextView(this);
            tSub.setText(balLabel);
            tSub.setTextSize(11.5f);
            tSub.setTextColor(i == toIdx[0] ? Color.WHITE : Color.parseColor("#64748B"));
            tPill.addView(tSub);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < wallets.size() - 1) tlp.setMarginEnd(RootDialogHelper.dp(this, 8));
            tPill.setLayoutParams(tlp);
            toPills.add(tPill);
            toRow.addView(tPill);

            final int idx = i;
            fPill.setOnClickListener(v -> {
                fromIdx[0] = idx;
                if (toIdx[0] == idx && wallets.size() > 1) {
                    toIdx[0] = (idx + 1) % wallets.size();
                }
                for (int j = 0; j < wallets.size(); j++) {
                    RootDialogHelper.styleChoicePill(this, fromPills.get(j), j == fromIdx[0]);
                    RootDialogHelper.styleChoicePill(this, toPills.get(j), j == toIdx[0]);
                }
            });
            tPill.setOnClickListener(v -> {
                toIdx[0] = idx;
                if (fromIdx[0] == idx && wallets.size() > 1) {
                    fromIdx[0] = (idx + 1) % wallets.size();
                }
                for (int j = 0; j < wallets.size(); j++) {
                    RootDialogHelper.styleChoicePill(this, fromPills.get(j), j == fromIdx[0]);
                    RootDialogHelper.styleChoicePill(this, toPills.get(j), j == toIdx[0]);
                }
            });
        }

        sh.body.addView(RootDialogHelper.makeLabel(this, "SỐ TIỀN CHUYỂN (VNĐ)"));
        EditText etAmt = RootDialogHelper.makeInput(this, "Ví dụ: 100000", null, InputType.TYPE_CLASS_NUMBER);
        sh.body.addView(etAmt);

        // Quick preset chips
        LinearLayout quickRow = new LinearLayout(this);
        quickRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qlp.topMargin = RootDialogHelper.dp(this, 6);
        quickRow.setLayoutParams(qlp);
        String[] qLabels = {"50k", "100k", "200k", "500k"};
        long[] qVals = {50000L, 100000L, 200000L, 500000L};
        for (int i = 0; i < qLabels.length; i++) {
            LinearLayout chip = RootDialogHelper.makeChoicePill(this, qLabels[i], false);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(RootDialogHelper.dp(this, 8), RootDialogHelper.dp(this, 6), RootDialogHelper.dp(this, 8), RootDialogHelper.dp(this, 6));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < qLabels.length - 1) clp.setMarginEnd(RootDialogHelper.dp(this, 6));
            chip.setLayoutParams(clp);
            final long val = qVals[i];
            chip.setOnClickListener(v -> etAmt.setText(String.valueOf(val)));
            quickRow.addView(chip);
        }
        sh.body.addView(quickRow);

        sh.body.addView(RootDialogHelper.makeLabel(this, "GHI CHÚ (KHÔNG BẮT BUỘC)"));
        EditText etNote = RootDialogHelper.makeInput(this, "Ví dụ: Nạp tiền vào thẻ", null, InputType.TYPE_CLASS_TEXT);
        sh.body.addView(etNote);

        sh.body.addView(RootDialogHelper.makeButtonRow(this, "Hủy", "Xác nhận chuyển", sh.dialog::dismiss, () -> {
            String from = wallets.get(fromIdx[0]).name;
            String to = wallets.get(toIdx[0]).name;
            if (from.equalsIgnoreCase(to)) {
                AppToast.info(this, "Vui lòng chọn 2 ví khác nhau!");
                return;
            }
            long parsedAmt = 0L;
            try { parsedAmt = Long.parseLong(etAmt.getText().toString().trim()); } catch (Exception ignored) {}
            if (parsedAmt <= 0) {
                AppToast.info(this, "Nhập số tiền hợp lệ > 0!");
                return;
            }
            final long amt = parsedAmt;
            String note = etNote.getText().toString().trim();
            sh.dialog.dismiss();

            try {
                org.json.JSONObject p = new org.json.JSONObject();
                p.put("fromWallet", from);
                p.put("toWallet", to);
                p.put("amount", amt);
                p.put("note", note);
                com.mywallet.network.TcpSocketClient.sendCommandAsync(this, "TRANSFER", p, tcpRes -> {
                    if (tcpRes.connected) {
                        if (tcpRes.success && tcpRes.data instanceof org.json.JSONArray) {
                            java.lang.reflect.Type listType = new com.google.gson.reflect.TypeToken<List<ApiModels.WalletDto>>() {}.getType();
                            List<ApiModels.WalletDto> list = new com.google.gson.Gson().fromJson(tcpRes.data.toString(), listType);
                            if (list != null) {
                                wallets.clear();
                                wallets.addAll(list);
                                renderWalletsList();
                            }
                            TransactionRepository.getInstance(WalletsActivity.this).syncWithServerAsync(null);
                            AppToast.success(WalletsActivity.this, "Chuyển tiền qua TCP Socket thành công!");
                        } else {
                            AppToast.error(WalletsActivity.this, tcpRes.message);
                        }
                        return;
                    }
                    transferViaHttpFallback(from, to, amt, note);
                });
            } catch (Exception ex) {
                transferViaHttpFallback(from, to, amt, note);
            }
        }));
        sh.dialog.show();
    }

    private void transferViaHttpFallback(String from, String to, long amt, String note) {
        ApiClient.getService(this)
                .transferWallets(new ApiModels.TransferRequest(from, to, amt, note))
                .enqueue(new Callback<ApiModels.ApiResponse<List<ApiModels.WalletDto>>>() {
                    @Override
                    public void onResponse(Call<ApiModels.ApiResponse<List<ApiModels.WalletDto>>> call,
                                           Response<ApiModels.ApiResponse<List<ApiModels.WalletDto>>> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().data != null) {
                            wallets.clear();
                            wallets.addAll(response.body().data);
                            renderWalletsList();
                            TransactionRepository.getInstance(WalletsActivity.this).syncWithServerAsync(null);
                            AppToast.success(WalletsActivity.this, "Chuyển tiền thành công!");
                        } else {
                            AppToast.error(WalletsActivity.this,
                                    ApiClient.extractErrorMessage(response, "Lỗi chuyển tiền"));
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiModels.ApiResponse<List<ApiModels.WalletDto>>> call, Throwable t) {
                        AppToast.error(WalletsActivity.this, "Lỗi kết nối server!");
                    }
                });
    }

    private void showAddBudgetDialog() {
        RootDialogHelper.SheetHolder sh = RootDialogHelper.createSheet(
                this,
                "Đặt hạn mức ngân sách",
                "Kiểm soát chi tiêu hàng tháng theo từng danh mục"
        );

        sh.body.addView(RootDialogHelper.makeLabel(this, "CHỌN DANH MỤC"));
        String[] cats = {"Mua sắm", "Ăn uống", "Cà phê", "Di chuyển", "Hóa đơn", "Khác"};
        final int[] selCat = {0};
        List<LinearLayout> catPills = new ArrayList<>();

        for (int rowIdx = 0; rowIdx < 2; rowIdx++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            if (rowIdx > 0) {
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.topMargin = RootDialogHelper.dp(this, 8);
                row.setLayoutParams(rlp);
            }
            for (int col = 0; col < 3; col++) {
                int idx = rowIdx * 3 + col;
                LinearLayout pill = RootDialogHelper.makeChoicePill(this, cats[idx], idx == 0);
                pill.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (col < 2) lp.setMarginEnd(RootDialogHelper.dp(this, 8));
                pill.setLayoutParams(lp);
                catPills.add(pill);
                row.addView(pill);

                final int cIdx = idx;
                pill.setOnClickListener(v -> {
                    selCat[0] = cIdx;
                    for (int j = 0; j < catPills.size(); j++) {
                        RootDialogHelper.styleChoicePill(this, catPills.get(j), j == cIdx);
                    }
                });
            }
            sh.body.addView(row);
        }

        sh.body.addView(RootDialogHelper.makeLabel(this, "HẠN MỨC THÁNG NÀY (VNĐ)"));
        EditText etLimit = RootDialogHelper.makeInput(this, "Ví dụ: 2000000", null, InputType.TYPE_CLASS_NUMBER);
        sh.body.addView(etLimit);

        LinearLayout quickRow = new LinearLayout(this);
        quickRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qlp.topMargin = RootDialogHelper.dp(this, 6);
        quickRow.setLayoutParams(qlp);
        String[] bLabels = {"1 triệu", "2 triệu", "5 triệu"};
        long[] bVals = {1000000L, 2000000L, 5000000L};
        for (int i = 0; i < bLabels.length; i++) {
            LinearLayout chip = RootDialogHelper.makeChoicePill(this, bLabels[i], false);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(RootDialogHelper.dp(this, 8), RootDialogHelper.dp(this, 6), RootDialogHelper.dp(this, 8), RootDialogHelper.dp(this, 6));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < bLabels.length - 1) clp.setMarginEnd(RootDialogHelper.dp(this, 8));
            chip.setLayoutParams(clp);
            final long val = bVals[i];
            chip.setOnClickListener(v -> etLimit.setText(String.valueOf(val)));
            quickRow.addView(chip);
        }
        sh.body.addView(quickRow);

        sh.body.addView(RootDialogHelper.makeButtonRow(this, "Hủy", "Lưu ngân sách", sh.dialog::dismiss, () -> {
            String cat = cats[selCat[0]];
            long limit = 0L;
            try { limit = Long.parseLong(etLimit.getText().toString().trim()); } catch (Exception ignored) {}
            if (limit <= 0) {
                AppToast.info(this, "Vui lòng nhập hạn mức > 0!");
                return;
            }
            sh.dialog.dismiss();
            ApiClient.getService(this)
                    .upsertBudget(new ApiModels.UpsertBudgetRequest(cat, limit, "MONTH"))
                    .enqueue(new Callback<ApiModels.ApiResponse<ApiModels.BudgetDto>>() {
                        @Override
                        public void onResponse(Call<ApiModels.ApiResponse<ApiModels.BudgetDto>> call,
                                               Response<ApiModels.ApiResponse<ApiModels.BudgetDto>> response) {
                            if (response.isSuccessful()) {
                                AppToast.success(WalletsActivity.this, "Đã lưu ngân sách " + cat + "!");
                                fetchBudgetsFromServer();
                            } else {
                                AppToast.error(WalletsActivity.this,
                                        ApiClient.extractErrorMessage(response, "Không lưu được ngân sách"));
                            }
                        }

                        @Override
                        public void onFailure(Call<ApiModels.ApiResponse<ApiModels.BudgetDto>> call, Throwable t) {
                            AppToast.error(WalletsActivity.this, "Lỗi kết nối server!");
                        }
                    });
        }));
        sh.dialog.show();
    }

    private void deleteBudget(long budgetId) {
        ApiClient.getService(this).deleteBudget(budgetId).enqueue(new Callback<ApiModels.ApiResponse<Object>>() {
            @Override
            public void onResponse(Call<ApiModels.ApiResponse<Object>> call, Response<ApiModels.ApiResponse<Object>> response) {
                AppToast.success(WalletsActivity.this, "Đã xóa ngân sách");
                fetchBudgetsFromServer();
            }

            @Override
            public void onFailure(Call<ApiModels.ApiResponse<Object>> call, Throwable t) {
                AppToast.error(WalletsActivity.this, "Không xóa được ngân sách");
            }
        });
    }
}
