package com.mywallet.activities;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsetsController;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RatingBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.mywallet.R;
import com.mywallet.databinding.ActivityProfileBinding;
import com.mywallet.models.TransactionModel;
import com.mywallet.network.ApiClient;
import com.mywallet.network.ApiModels;
import com.mywallet.network.AuthSessionManager;
import com.mywallet.repositories.TransactionRepository;
import com.mywallet.repositories.WalletDatabaseHelper;
import com.mywallet.utils.AppToast;
import com.mywallet.utils.AvatarUtils;
import com.mywallet.utils.BottomNavHelper;
import com.mywallet.utils.RootDialogHelper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Tab 5: Hồ sơ cá nhân, tải/đổi ảnh đại diện, chỉnh sửa thông tin, đổi mật khẩu, thông báo & đánh giá.
 */
public class ProfileActivity extends AppCompatActivity {

    private ActivityProfileBinding binding;
    private AuthSessionManager sessionManager;
    private float touchDownX, touchDownY;
    private long touchDownTime;

    private final ActivityResultLauncher<String> galleryAvatarLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    handlePickedAvatar(uri);
                }
            }
    );

    private final ActivityResultLauncher<Intent> cameraAvatarLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String uriStr = result.getData().getStringExtra(CameraActivity.EXTRA_IMAGE_URI);
                    if (uriStr != null) {
                        handlePickedAvatar(Uri.parse(uriStr));
                    }
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityProfileBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        sessionManager = AuthSessionManager.getInstance(this);
        configureSystemBarsLight();
        setupBottomNav();
        setupListeners();
        bindUserInfo();
    }

    @Override
    protected void onResume() {
        super.onResume();
        setupBottomNav();
        bindUserInfo();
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
            if (dt < 500 && dx > thresholdPx && Math.abs(dx) > Math.abs(dy) * 1.45f) {
                MotionEvent cancel = MotionEvent.obtain(ev);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
                BottomNavHelper.navigateToTab(this, 4, 3);
                return true;
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    private void setupBottomNav() {
        BottomNavHelper.setupNavBar(
                this,
                4,
                binding.viewBottomNavPillProfile,
                new View[]{binding.navHome, binding.navAnalytics, binding.navReceipt, binding.navCard, binding.navProfile},
                new android.widget.ImageView[]{binding.ivNavHome, binding.ivNavAnalytics, binding.ivNavReceipt, binding.ivNavCard, binding.ivNavUser}
        );
    }

    private void bindUserInfo() {
        String name = sessionManager.getFullName();
        String username = sessionManager.getUsername();
        String email = sessionManager.getEmail();
        binding.tvProfileFullName.setText((name != null && !name.isEmpty()) ? name : "Khách");
        boolean loggedIn = sessionManager.isLoggedIn();
        binding.tvProfileEmail.setText(loggedIn
                ? ("@" + username + " · " + email + (sessionManager.isAdmin() ? " · ADMIN" : ""))
                : "Chưa đăng nhập");
        binding.btnLogoutProfile.setText(loggedIn ? "Đăng xuất" : "Đăng nhập / Đăng ký");
        binding.tvStatCurrency.setText(sessionManager.getDefaultCurrency());

        int adminVis = sessionManager.isAdmin() ? View.VISIBLE : View.GONE;
        binding.divAdminConsole.setVisibility(adminVis);
        binding.rowAdminConsole.setVisibility(adminVis);

        String avatar = sessionManager.getAvatarUrl();
        AvatarUtils.bindAvatar(
                this,
                binding.ivProfileAvatar,
                avatar,
                R.drawable.ic_app_logo_3d,
                0,
                4
        );

        List<TransactionModel> all = TransactionRepository.getInstance(this).getAllTransactions();
        binding.tvStatTxCount.setText(String.valueOf(all.size()));
        Set<String> places = new HashSet<>();
        for (TransactionModel tx : all) {
            if (tx.hasLocation() && tx.getLocationName() != null && !tx.getLocationName().isEmpty()) {
                places.add(tx.getLocationName());
            }
        }
        binding.tvStatPlacesCount.setText(String.valueOf(places.size()));
    }

    private void setupListeners() {
        View.OnClickListener avatarClick = v -> showAvatarPickerSheet();
        binding.flProfileAvatarWrap.setOnClickListener(avatarClick);
        binding.ivProfileAvatar.setOnClickListener(avatarClick);
        binding.tvChangeAvatarHint.setOnClickListener(avatarClick);
        binding.rowEditProfile.setOnClickListener(v -> showEditProfileDialog());
        binding.rowChangePassword.setOnClickListener(v -> showChangePasswordDialog());
        binding.rowNotifications.setOnClickListener(v -> showNotificationsDialog());
        binding.rowSyncNow.setOnClickListener(v -> {
            TransactionRepository.getInstance(this).syncWithServerAsync(ok -> {
                bindUserInfo();
                if (ok) AppToast.success(this, "Đã đồng bộ dữ liệu!");
                else AppToast.info(this, "Đang dùng dữ liệu ngoại tuyến");
            });
        });
        binding.rowRateApp.setOnClickListener(v -> showRateAppDialog());
        binding.rowTcpConsole.setOnClickListener(v -> startActivity(new Intent(this, TcpClientActivity.class)));
        binding.rowAdminConsole.setOnClickListener(v -> startActivity(new Intent(this, AdminActivity.class)));
        binding.btnLogoutProfile.setOnClickListener(v -> {
            sessionManager.clearSession();
            TransactionRepository.getInstance(this).reloadForCurrentUser();
            Intent i = new Intent(this, AuthActivity.class);
            i.putExtra("force_auth", true);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            finish();
        });
    }

    private void showAvatarPickerSheet() {
        RootDialogHelper.SheetHolder sh = RootDialogHelper.createSheet(
                this,
                "Cập nhật ảnh đại diện",
                "Ảnh sẽ hiển thị trên Trang chủ, Hồ sơ và Nhật ký hệ thống"
        );
        LinearLayout optCam = RootDialogHelper.makeChoicePill(this, "Chụp ảnh bằng Camera", true);
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp1.bottomMargin = RootDialogHelper.dp(this, 10);
        optCam.setLayoutParams(lp1);
        optCam.setOnClickListener(v -> {
            sh.dialog.dismiss();
            Intent intent = new Intent(this, CameraActivity.class);
            intent.putExtra(CameraActivity.EXTRA_MODE, CameraActivity.MODE_AVATAR);
            cameraAvatarLauncher.launch(intent);
        });
        sh.body.addView(optCam);

        LinearLayout optGallery = RootDialogHelper.makeChoicePill(this, "Chọn ảnh từ Thư viện", false);
        optGallery.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        optGallery.setOnClickListener(v -> {
            sh.dialog.dismiss();
            galleryAvatarLauncher.launch("image/*");
        });
        sh.body.addView(optGallery);

        sh.dialog.show();
    }

    private void handlePickedAvatar(Uri uri) {
        String dataUrl = AvatarUtils.encodeUriToDataUrl(this, uri);
        if (dataUrl == null || dataUrl.isEmpty()) {
            AppToast.error(this, "Không thể đọc tệp ảnh vừa chọn!");
            return;
        }
        String cleanName = sessionManager.getFullName();
        String cur = sessionManager.getDefaultCurrency();
        sessionManager.markOnboardingLocal(cleanName, cur, "vi", "vi", dataUrl);
        if (sessionManager.getUserId() > 0) {
            WalletDatabaseHelper.getInstance(this).upsertLocalUser(
                    sessionManager.getUserId(), sessionManager.getUsername(),
                    sessionManager.getEmail(), cleanName, dataUrl, cur, "vi", "vi", true
            );
        }
        bindUserInfo();

        if (!sessionManager.isLoggedIn()) {
            AppToast.success(this, "Đã cập nhật ảnh đại diện!");
            return;
        }

        ApiClient.getService(this)
                .uploadAvatar(new ApiModels.AvatarUpdateRequest(dataUrl))
                .enqueue(new Callback<ApiModels.ApiResponse<ApiModels.UserDto>>() {
                    @Override
                    public void onResponse(Call<ApiModels.ApiResponse<ApiModels.UserDto>> call,
                                           Response<ApiModels.ApiResponse<ApiModels.UserDto>> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().data != null) {
                            sessionManager.saveUser(response.body().data);
                            bindUserInfo();
                            AppToast.success(ProfileActivity.this, "Đã tải ảnh đại diện lên hệ thống!");
                        } else {
                            AppToast.info(ProfileActivity.this, "Đã lưu ảnh đại diện cục bộ");
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiModels.ApiResponse<ApiModels.UserDto>> call, Throwable t) {
                        AppToast.info(ProfileActivity.this, "Đã lưu ảnh cục bộ (chưa đồng bộ mạng)");
                    }
                });
    }

    private void showEditProfileDialog() {
        RootDialogHelper.SheetHolder sh = RootDialogHelper.createSheet(
                this,
                "Chỉnh sửa hồ sơ",
                "Cập nhật tên hiển thị và đơn vị tiền tệ mặc định"
        );

        sh.body.addView(RootDialogHelper.makeLabel(this, "TÊN HIỂN THỊ"));
        EditText etName = RootDialogHelper.makeInput(this, "Nhập tên của bạn", sessionManager.getFullName(), InputType.TYPE_CLASS_TEXT);
        sh.body.addView(etName);

        sh.body.addView(RootDialogHelper.makeLabel(this, "ĐƠN VỊ TIỀN TỆ"));
        String[] currencies = {"VND", "USD", "EUR", "JPY", "KRW", "GBP"};
        final String[] selectedCur = {sessionManager.getDefaultCurrency()};
        if (selectedCur[0] == null || selectedCur[0].isEmpty()) selectedCur[0] = "VND";

        LinearLayout gridRow1 = new LinearLayout(this);
        gridRow1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout gridRow2 = new LinearLayout(this);
        gridRow2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r2Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        r2Lp.topMargin = RootDialogHelper.dp(this, 8);
        gridRow2.setLayoutParams(r2Lp);

        List<LinearLayout> curPills = new ArrayList<>();
        for (int i = 0; i < currencies.length; i++) {
            final String code = currencies[i];
            LinearLayout pill = RootDialogHelper.makeChoicePill(this, code, code.equalsIgnoreCase(selectedCur[0]));
            pill.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i % 3 != 2) lp.setMarginEnd(RootDialogHelper.dp(this, 8));
            pill.setLayoutParams(lp);
            curPills.add(pill);
            if (i < 3) gridRow1.addView(pill);
            else gridRow2.addView(pill);

            final int idx = i;
            pill.setOnClickListener(v -> {
                selectedCur[0] = currencies[idx];
                for (int j = 0; j < curPills.size(); j++) {
                    RootDialogHelper.styleChoicePill(this, curPills.get(j), j == idx);
                }
            });
        }
        sh.body.addView(gridRow1);
        sh.body.addView(gridRow2);

        LinearLayout picPill = RootDialogHelper.makeChoicePill(this, "Đổi ảnh đại diện ngay", false);
        LinearLayout.LayoutParams picLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        picLp.topMargin = RootDialogHelper.dp(this, 12);
        picPill.setLayoutParams(picLp);
        picPill.setGravity(Gravity.CENTER);
        picPill.setOnClickListener(v -> {
            sh.dialog.dismiss();
            showAvatarPickerSheet();
        });
        sh.body.addView(picPill);

        sh.body.addView(RootDialogHelper.makeButtonRow(this, "Hủy", "Lưu thay đổi", sh.dialog::dismiss, () -> {
            String newName = etName.getText().toString().trim();
            String newCur = selectedCur[0];
            if (newName.isEmpty()) {
                AppToast.info(this, "Tên không được để trống!");
                return;
            }
            sh.dialog.dismiss();
            sessionManager.markOnboardingLocal(newName, newCur, "vi", "vi", sessionManager.getAvatarUrl());
            if (sessionManager.getUserId() > 0) {
                WalletDatabaseHelper.getInstance(this).upsertLocalUser(
                        sessionManager.getUserId(), sessionManager.getUsername(),
                        sessionManager.getEmail(), newName, sessionManager.getAvatarUrl(),
                        newCur, "vi", "vi", true
                );
            }
            ApiModels.OnboardingRequest req = new ApiModels.OnboardingRequest();
            req.fullName = newName;
            req.avatarUrl = sessionManager.getAvatarUrl();
            req.defaultCurrency = newCur;
            req.onboardingCompleted = true;
            ApiClient.getService(this).updateOnboarding(req).enqueue(new Callback<ApiModels.ApiResponse<ApiModels.UserDto>>() {
                @Override
                public void onResponse(Call<ApiModels.ApiResponse<ApiModels.UserDto>> call,
                                       Response<ApiModels.ApiResponse<ApiModels.UserDto>> response) {
                    if (response.isSuccessful() && response.body() != null && response.body().data != null) {
                        sessionManager.saveUser(response.body().data);
                    }
                    bindUserInfo();
                    AppToast.success(ProfileActivity.this, "Đã cập nhật hồ sơ!");
                }

                @Override
                public void onFailure(Call<ApiModels.ApiResponse<ApiModels.UserDto>> call, Throwable t) {
                    bindUserInfo();
                    AppToast.info(ProfileActivity.this, "Đã lưu hồ sơ cục bộ");
                }
            });
        }));
        sh.dialog.show();
    }

    private void showChangePasswordDialog() {
        RootDialogHelper.SheetHolder sh = RootDialogHelper.createSheet(
                this,
                "Đổi mật khẩu",
                "Mật khẩu mới cần tối thiểu 6 ký tự"
        );
        sh.body.addView(RootDialogHelper.makeLabel(this, "MẬT KHẨU HIỆN TẠI"));
        EditText etOld = RootDialogHelper.makeInput(this, "Nhập mật khẩu hiện tại", null,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        sh.body.addView(etOld);

        sh.body.addView(RootDialogHelper.makeLabel(this, "MẬT KHẨU MỚI"));
        EditText etNew = RootDialogHelper.makeInput(this, "Nhập mật khẩu mới", null,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        sh.body.addView(etNew);

        sh.body.addView(RootDialogHelper.makeButtonRow(this, "Hủy", "Cập nhật", sh.dialog::dismiss, () -> {
            String oldP = etOld.getText().toString();
            String newP = etNew.getText().toString();
            if (newP.length() < 6) {
                AppToast.info(this, "Mật khẩu mới tối thiểu 6 ký tự!");
                return;
            }
            sh.dialog.dismiss();
            ApiClient.getService(this)
                    .changePassword(new ApiModels.PasswordChangeRequest(oldP, newP))
                    .enqueue(new Callback<ApiModels.ApiResponse<Object>>() {
                        @Override
                        public void onResponse(Call<ApiModels.ApiResponse<Object>> call,
                                               Response<ApiModels.ApiResponse<Object>> response) {
                            if (response.isSuccessful()) {
                                AppToast.success(ProfileActivity.this, "Đã đổi mật khẩu thành công!");
                            } else {
                                AppToast.error(ProfileActivity.this,
                                        ApiClient.extractErrorMessage(response, "Mật khẩu cũ không đúng"));
                            }
                        }

                        @Override
                        public void onFailure(Call<ApiModels.ApiResponse<Object>> call, Throwable t) {
                            AppToast.error(ProfileActivity.this, "Không kết nối được server!");
                        }
                    });
        }));
        sh.dialog.show();
    }

    private void showNotificationsDialog() {
        ApiClient.getService(this).getNotifications().enqueue(new Callback<ApiModels.ApiResponse<List<ApiModels.NotificationDto>>>() {
            @Override
            public void onResponse(Call<ApiModels.ApiResponse<List<ApiModels.NotificationDto>>> call,
                                   Response<ApiModels.ApiResponse<List<ApiModels.NotificationDto>>> response) {
                RootDialogHelper.SheetHolder sh = RootDialogHelper.createSheet(
                        ProfileActivity.this,
                        "Thông báo hệ thống",
                        "Cập nhật mới nhất dành cho tài khoản của bạn"
                );
                if (response.isSuccessful() && response.body() != null && response.body().data != null && !response.body().data.isEmpty()) {
                    for (ApiModels.NotificationDto n : response.body().data) {
                        LinearLayout card = RootDialogHelper.makeChoicePill(ProfileActivity.this, n.title, false);
                        TextView contentTv = new TextView(ProfileActivity.this);
                        contentTv.setText(n.content);
                        contentTv.setTextColor(Color.parseColor("#475569"));
                        contentTv.setTextSize(12.5f);
                        card.addView(contentTv);
                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                        lp.bottomMargin = RootDialogHelper.dp(ProfileActivity.this, 8);
                        card.setLayoutParams(lp);
                        sh.body.addView(card);
                    }
                } else {
                    TextView empty = new TextView(ProfileActivity.this);
                    empty.setText("Chưa có thông báo mới nào.");
                    empty.setTextColor(Color.parseColor("#64748B"));
                    empty.setPadding(0, RootDialogHelper.dp(ProfileActivity.this, 12), 0, RootDialogHelper.dp(ProfileActivity.this, 8));
                    sh.body.addView(empty);
                }
                sh.body.addView(RootDialogHelper.makePrimaryButton(ProfileActivity.this, "Đóng", v -> sh.dialog.dismiss()));
                sh.dialog.show();
            }

            @Override
            public void onFailure(Call<ApiModels.ApiResponse<List<ApiModels.NotificationDto>>> call, Throwable t) {
                AppToast.info(ProfileActivity.this, "Chưa tải được thông báo");
            }
        });
    }

    private void showRateAppDialog() {
        RootDialogHelper.SheetHolder sh = RootDialogHelper.createSheet(
                this,
                "Đánh giá My Wallet",
                "Ý kiến của bạn giúp ứng dụng hoàn thiện hơn"
        );
        RatingBar rb = new RatingBar(this, null, android.R.attr.ratingBarStyle);
        rb.setNumStars(5);
        rb.setStepSize(1f);
        rb.setRating(5f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.topMargin = RootDialogHelper.dp(this, 6);
        lp.bottomMargin = RootDialogHelper.dp(this, 10);
        rb.setLayoutParams(lp);
        sh.body.addView(rb);

        sh.body.addView(RootDialogHelper.makeLabel(this, "NHẬN XÉT"));
        EditText etComment = RootDialogHelper.makeInput(this, "Chia sẻ cảm nhận của bạn...", null, InputType.TYPE_CLASS_TEXT);
        sh.body.addView(etComment);

        sh.body.addView(RootDialogHelper.makeButtonRow(this, "Hủy", "Gửi đánh giá", sh.dialog::dismiss, () -> {
            int stars = Math.max(1, (int) rb.getRating());
            String comment = etComment.getText().toString().trim();
            sh.dialog.dismiss();
            ApiClient.getService(this)
                    .createReview(new ApiModels.CreateReviewRequest(stars, comment))
                    .enqueue(new Callback<ApiModels.ApiResponse<ApiModels.ReviewDto>>() {
                        @Override
                        public void onResponse(Call<ApiModels.ApiResponse<ApiModels.ReviewDto>> call,
                                               Response<ApiModels.ApiResponse<ApiModels.ReviewDto>> response) {
                            if (response.isSuccessful()) {
                                AppToast.success(ProfileActivity.this, "Cảm ơn đánh giá " + stars + " sao của bạn!");
                            } else {
                                AppToast.error(ProfileActivity.this, "Không gửi được đánh giá!");
                            }
                        }

                        @Override
                        public void onFailure(Call<ApiModels.ApiResponse<ApiModels.ReviewDto>> call, Throwable t) {
                            AppToast.error(ProfileActivity.this, "Lỗi kết nối server!");
                        }
                    });
        }));
        sh.dialog.show();
    }
}
