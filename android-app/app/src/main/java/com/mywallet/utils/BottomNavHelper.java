package com.mywallet.utils;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.widget.ImageView;

import com.mywallet.R;
import com.mywallet.activities.AnalyticsActivity;
import com.mywallet.activities.HomeActivity;
import com.mywallet.activities.ProfileActivity;
import com.mywallet.activities.TransactionBrowseActivity;
import com.mywallet.activities.WalletsActivity;

/**
 * Điều hướng thống nhất & hiệu ứng trượt pill nước mượt mà cho cả 5 tab đáy màn hình.
 * Index: 0 = Home, 1 = Analytics, 2 = Receipt/Browse, 3 = Wallets, 4 = Profile.
 */
public final class BottomNavHelper {

    private static final PathInterpolator LIQUID_EASE = new PathInterpolator(0.22f, 1f, 0.36f, 1f);
    private static final int COLOR_ACTIVE = Color.parseColor("#60A5FA");
    private static final int COLOR_INACTIVE = Color.parseColor("#9CA3AF");

    private BottomNavHelper() {}

    public static void setupNavBar(
            final Activity activity,
            final int activeIndex,
            final View pillView,
            final View[] tabContainers,
            final ImageView[] tabIcons
    ) {
        if (tabContainers == null || tabContainers.length < 5) return;

        for (int i = 0; i < 5; i++) {
            final int targetIdx = i;
            if (tabIcons != null && i < tabIcons.length && tabIcons[i] != null) {
                tabIcons[i].setColorFilter(i == activeIndex ? COLOR_ACTIVE : COLOR_INACTIVE);
            }
            if (tabContainers[i] != null) {
                tabContainers[i].setOnClickListener(v -> {
                    if (targetIdx == activeIndex) return;
                    positionPill(pillView, tabContainers[targetIdx], true);
                    if (tabIcons != null) {
                        for (int j = 0; j < tabIcons.length; j++) {
                            if (tabIcons[j] != null) {
                                tabIcons[j].setColorFilter(j == targetIdx ? COLOR_ACTIVE : COLOR_INACTIVE);
                            }
                        }
                    }
                    navigateToTab(activity, activeIndex, targetIdx);
                });
            }
        }

        if (pillView != null && tabContainers[activeIndex] != null) {
            tabContainers[activeIndex].post(() -> positionPill(pillView, tabContainers[activeIndex], false));
        }
    }

    public static void positionPill(View pillView, View targetTab, boolean animate) {
        if (pillView == null || targetTab == null) return;
        float targetX = targetTab.getLeft() + (targetTab.getWidth() - pillView.getWidth()) / 2f;
        if (animate) {
            pillView.animate()
                    .translationX(targetX)
                    .setDuration(290)
                    .setInterpolator(LIQUID_EASE)
                    .start();
        } else {
            pillView.setTranslationX(targetX);
        }
    }

    public static void navigateToTab(Activity activity, int fromIndex, int targetIndex) {
        Class<?> cls;
        switch (targetIndex) {
            case 0: cls = HomeActivity.class; break;
            case 1: cls = AnalyticsActivity.class; break;
            case 2: cls = TransactionBrowseActivity.class; break;
            case 3: cls = WalletsActivity.class; break;
            case 4: cls = ProfileActivity.class; break;
            default: return;
        }
        Intent intent = new Intent(activity, cls);
        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        activity.startActivity(intent);
        if (targetIndex > fromIndex) {
            activity.overridePendingTransition(R.anim.tab_slide_in_right, R.anim.tab_slide_out_left);
        } else {
            activity.overridePendingTransition(R.anim.tab_slide_in_left, R.anim.tab_slide_out_right);
        }
    }
}
