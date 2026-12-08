package com.mywallet.activities;

import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.StaggeredGridLayoutManager;

import com.mywallet.R;
import com.mywallet.adapters.BrowseTransactionAdapter;
import com.mywallet.databinding.ActivityTransactionBrowseBinding;
import com.mywallet.models.BrowseCardModel;
import com.mywallet.models.TransactionModel;
import com.mywallet.repositories.TransactionRepository;
import com.mywallet.utils.AppToast;
import com.mywallet.utils.BottomNavHelper;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Tab 3: Duyệt giao dịch & Hóa đơn (tìm kiếm + lọc thời gian, loại thu/chi, ví, danh mục từ DB thật).
 */
public class TransactionBrowseActivity extends AppCompatActivity {

    private ActivityTransactionBrowseBinding binding;
    private BrowseTransactionAdapter adapter;
    private final List<BrowseCardModel> cardList = new ArrayList<>();

    private String currentTimeFilter = "Tất cả";
    private String currentTypeFilter = "ALL"; // ALL, EXPENSE, INCOME
    private String currentWalletFilter = "ALL"; // ALL, Wallet, Bank
    private String currentCategoryFilter = ""; // empty = all
    private String currentQuery = "";

    private float touchDownX, touchDownY;
    private long touchDownTime;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityTransactionBrowseBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setupBottomNav();
        setupListeners();
        setupRecyclerView();
    }

    @Override
    protected void onResume() {
        super.onResume();
        setupBottomNav();
        applyFiltersAndReload();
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
                    BottomNavHelper.navigateToTab(this, 2, 3);
                } else {
                    BottomNavHelper.navigateToTab(this, 2, 1);
                }
                return true;
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    private void setupBottomNav() {
        BottomNavHelper.setupNavBar(
                this,
                2,
                binding.viewBottomNavPillBrowse,
                new View[]{binding.navHome, binding.navAnalytics, binding.navReceipt, binding.navCard, binding.navProfile},
                new ImageView[]{binding.ivNavHome, binding.ivNavAnalytics, binding.ivNavReceipt, binding.ivNavCard, binding.ivNavUser}
        );
    }

    private void setupListeners() {
        binding.btnClose.setOnClickListener(v -> {
            finish();
            overridePendingTransition(R.anim.tab_slide_in_left, R.anim.tab_slide_out_right);
        });

        binding.etSearchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void afterTextChanged(Editable s) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentQuery = s != null ? s.toString().trim().toLowerCase(Locale.ROOT) : "";
                applyFiltersAndReload();
            }
        });

        binding.pillFilterTime.setOnClickListener(v ->
                binding.layoutTimeFilterOverlay.setVisibility(View.VISIBLE));

        binding.viewDismissBackdrop.setOnClickListener(v ->
                binding.layoutTimeFilterOverlay.setVisibility(View.GONE));

        binding.menuTimeAll.setOnClickListener(v -> selectTimeFilter("Tất cả", binding.ivCheckAll));
        binding.menuTimeToday.setOnClickListener(v -> selectTimeFilter("Hôm nay", binding.ivCheckToday));
        binding.menuTime7Days.setOnClickListener(v -> selectTimeFilter("7 ngày qua", binding.ivCheck7Days));
        binding.menuTimeThisMonth.setOnClickListener(v -> selectTimeFilter("Tháng này", binding.ivCheckThisMonth));
        binding.menuTimePrevMonth.setOnClickListener(v -> selectTimeFilter("Tháng trước", binding.ivCheckPrevMonth));
        binding.menuTimeThisYear.setOnClickListener(v -> selectTimeFilter("Năm nay", binding.ivCheckThisYear));

        binding.pillFilterAll.setOnClickListener(v -> selectTypeFilter("ALL"));
        binding.pillFilterExpense.setOnClickListener(v -> selectTypeFilter("EXPENSE"));
        binding.pillFilterIncome.setOnClickListener(v -> selectTypeFilter("INCOME"));

        binding.pillFilterCard.setOnClickListener(v -> {
            if ("ALL".equals(currentWalletFilter)) {
                currentWalletFilter = "Wallet";
                binding.pillFilterCard.setBackgroundResource(R.drawable.bg_pill_filter_active);
                AppToast.info(this, "Lọc theo ví: Wallet");
            } else if ("Wallet".equals(currentWalletFilter)) {
                currentWalletFilter = "Bank";
                binding.pillFilterCard.setBackgroundResource(R.drawable.bg_pill_filter_active);
                AppToast.info(this, "Lọc theo ví: Bank");
            } else {
                currentWalletFilter = "ALL";
                binding.pillFilterCard.setBackgroundResource(R.drawable.bg_pill_filter_inactive);
                AppToast.info(this, "Hiển thị tất cả ví");
            }
            applyFiltersAndReload();
        });

        binding.chipCategoryShopping.setOnClickListener(v -> toggleCategoryChip("Mua sắm"));
        binding.chipCategoryFood.setOnClickListener(v -> toggleCategoryChip("Ăn uống"));
        binding.chipAllCategories.setOnClickListener(v -> showCategoryPicker());
    }

    private void selectTypeFilter(String type) {
        currentTypeFilter = type;
        binding.pillFilterAll.setBackgroundResource("ALL".equals(type) ? R.drawable.bg_pill_filter_active : R.drawable.bg_pill_filter_inactive);
        binding.pillFilterAll.setTextColor(Color.parseColor("ALL".equals(type) ? "#FFFFFF" : "#0F172A"));

        binding.pillFilterExpense.setBackgroundResource("EXPENSE".equals(type) ? R.drawable.bg_pill_filter_active : R.drawable.bg_pill_filter_inactive);
        binding.pillFilterExpense.setTextColor(Color.parseColor("EXPENSE".equals(type) ? "#FFFFFF" : "#0F172A"));

        binding.pillFilterIncome.setBackgroundResource("INCOME".equals(type) ? R.drawable.bg_pill_filter_active : R.drawable.bg_pill_filter_inactive);
        binding.pillFilterIncome.setTextColor(Color.parseColor("INCOME".equals(type) ? "#FFFFFF" : "#0F172A"));

        applyFiltersAndReload();
    }

    private void toggleCategoryChip(String cat) {
        if (cat.equalsIgnoreCase(currentCategoryFilter)) {
            currentCategoryFilter = "";
        } else {
            currentCategoryFilter = cat;
        }
        updateCategoryChipUI();
        applyFiltersAndReload();
    }

    private void showCategoryPicker() {
        final String[] cats = {"Tất cả danh mục", "Mua sắm", "Ăn uống", "Cà phê", "Di chuyển", "Hóa đơn", "Lương", "Khác"};
        new AlertDialog.Builder(this)
                .setTitle("Chọn danh mục")
                .setItems(cats, (d, which) -> {
                    currentCategoryFilter = (which == 0) ? "" : cats[which];
                    updateCategoryChipUI();
                    applyFiltersAndReload();
                })
                .show();
    }

    private void updateCategoryChipUI() {
        binding.chipCategoryShopping.setBackgroundResource(
                "Mua sắm".equalsIgnoreCase(currentCategoryFilter) ? R.drawable.bg_pill_filter_active : R.drawable.bg_pill_filter_inactive);
        binding.chipCategoryFood.setBackgroundResource(
                "Ăn uống".equalsIgnoreCase(currentCategoryFilter) ? R.drawable.bg_pill_filter_active : R.drawable.bg_pill_filter_inactive);
        binding.chipAllCategories.setBackgroundResource(
                (!currentCategoryFilter.isEmpty() && !"Mua sắm".equalsIgnoreCase(currentCategoryFilter)
                        && !"Ăn uống".equalsIgnoreCase(currentCategoryFilter))
                        ? R.drawable.bg_pill_filter_active : R.drawable.bg_pill_filter_inactive);
    }

    private void selectTimeFilter(String label, ImageView activeCheck) {
        binding.layoutTimeFilterOverlay.setVisibility(View.GONE);
        currentTimeFilter = label;

        if ("Tất cả".equals(label)) {
            binding.tvFilterTime.setText("Thời gian");
            binding.pillFilterTime.setBackgroundResource(R.drawable.bg_pill_filter_inactive);
            binding.tvFilterTime.setTextColor(Color.parseColor("#1E293B"));
        } else {
            binding.tvFilterTime.setText(label);
            binding.pillFilterTime.setBackgroundResource(R.drawable.bg_pill_filter_active);
            binding.tvFilterTime.setTextColor(Color.WHITE);
        }

        binding.ivCheckAll.setVisibility(View.INVISIBLE);
        binding.ivCheckToday.setVisibility(View.INVISIBLE);
        binding.ivCheck7Days.setVisibility(View.INVISIBLE);
        binding.ivCheckThisMonth.setVisibility(View.INVISIBLE);
        binding.ivCheckPrevMonth.setVisibility(View.INVISIBLE);
        binding.ivCheckThisYear.setVisibility(View.INVISIBLE);

        if (activeCheck != null) {
            activeCheck.setVisibility(View.VISIBLE);
        }

        applyFiltersAndReload();
    }

    private void setupRecyclerView() {
        StaggeredGridLayoutManager layoutManager = new StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL);
        binding.rvBrowseCards.setLayoutManager(layoutManager);

        adapter = new BrowseTransactionAdapter(this, cardList);
        binding.rvBrowseCards.setAdapter(adapter);
        applyFiltersAndReload();
    }

    private void applyFiltersAndReload() {
        cardList.clear();
        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        Calendar now = Calendar.getInstance();
        String todayStr = iso.format(now.getTime());

        String startDate = "0000-01-01";
        String endDate = "9999-12-31";
        if ("Hôm nay".equals(currentTimeFilter)) {
            startDate = todayStr;
            endDate = todayStr;
        } else if ("7 ngày qua".equals(currentTimeFilter)) {
            Calendar c = (Calendar) now.clone();
            c.add(Calendar.DAY_OF_MONTH, -6);
            startDate = iso.format(c.getTime());
            endDate = todayStr;
        } else if ("Tháng này".equals(currentTimeFilter)) {
            Calendar c = (Calendar) now.clone();
            c.set(Calendar.DAY_OF_MONTH, 1);
            startDate = iso.format(c.getTime());
        } else if ("Tháng trước".equals(currentTimeFilter)) {
            Calendar c = (Calendar) now.clone();
            c.add(Calendar.MONTH, -1);
            c.set(Calendar.DAY_OF_MONTH, 1);
            startDate = iso.format(c.getTime());
            Calendar e = (Calendar) c.clone();
            e.set(Calendar.DAY_OF_MONTH, e.getActualMaximum(Calendar.DAY_OF_MONTH));
            endDate = iso.format(e.getTime());
        } else if ("Năm nay".equals(currentTimeFilter)) {
            int y = now.get(Calendar.YEAR);
            startDate = y + "-01-01";
            endDate = y + "-12-31";
        }

        DecimalFormat fmt = new DecimalFormat("#,###");
        List<TransactionModel> list = TransactionRepository.getInstance(this)
                .filterTransactions(startDate, endDate, currentWalletFilter);

        for (TransactionModel tx : list) {
            long amt = tx.getAmount();
            if ("EXPENSE".equals(currentTypeFilter) && amt >= 0) continue;
            if ("INCOME".equals(currentTypeFilter) && amt <= 0) continue;
            if (!currentCategoryFilter.isEmpty() && !currentCategoryFilter.equalsIgnoreCase(tx.getCategory())) {
                continue;
            }
            if (!currentQuery.isEmpty()) {
                String haystack = (tx.getTitle() + " " + tx.getCategory() + " " + tx.getWallet()
                        + " " + tx.getLocationName() + " " + Math.abs(amt)).toLowerCase(Locale.ROOT);
                if (!haystack.contains(currentQuery)) continue;
            }

            String amtText = (amt < 0 ? "-" : "+") + fmt.format(Math.abs(amt)) + "đ";
            String shortDate = formatShortDate(tx.getDate());
            boolean hasPhoto = tx.getPhotoUri() != null && !tx.getPhotoUri().isEmpty();
            int cardHeight = hasPhoto ? 240 : 190;
            cardList.add(new BrowseCardModel(
                    tx.getId(),
                    amtText,
                    shortDate,
                    tx.getCategory(),
                    "#3B82F6",
                    0,
                    tx.getIconBgColor(),
                    tx.getIconRes(),
                    cardHeight,
                    tx.getPhotoUri(),
                    tx.getWallet(),
                    tx.getTime()));
        }

        binding.tvEmptyBrowse.setVisibility(cardList.isEmpty() ? View.VISIBLE : View.GONE);
        adapter.notifyDataSetChanged();
    }

    private String formatShortDate(String iso) {
        if (iso == null || iso.length() < 10)
            return "";
        try {
            int m = Integer.parseInt(iso.substring(5, 7));
            int d = Integer.parseInt(iso.substring(8, 10));
            return d + " thg " + m;
        } catch (Exception e) {
            return iso;
        }
    }
}
