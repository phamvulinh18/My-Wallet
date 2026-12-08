package com.mywallet.utils;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.mywallet.R;

/**
 * Helper tạo Bottom Sheet & Dialog đồng bộ thiết kế Root Pastel Blue (#FFFFFF / #F0F6FD / #D4E5F7).
 */
public final class RootDialogHelper {

    public static final class SheetHolder {
        public final BottomSheetDialog dialog;
        public final LinearLayout body;

        public SheetHolder(BottomSheetDialog dialog, LinearLayout body) {
            this.dialog = dialog;
            this.body = body;
        }
    }

    private RootDialogHelper() {}

    public static int dp(Context ctx, int dp) {
        return Math.round(dp * ctx.getResources().getDisplayMetrics().density);
    }

    public static SheetHolder createSheet(Context ctx, String title, String subtitle) {
        BottomSheetDialog dialog = new BottomSheetDialog(ctx, com.google.android.material.R.style.Theme_Design_Light_BottomSheetDialog);
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.bg_bottom_sheet_light);
        root.setPadding(dp(ctx, 20), dp(ctx, 12), dp(ctx, 20), dp(ctx, 28));

        // Drag handle pill
        View handle = new View(ctx);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(ctx, 40), dp(ctx, 4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.bottomMargin = dp(ctx, 14);
        handle.setLayoutParams(hlp);
        GradientDrawable handleBg = new GradientDrawable();
        handleBg.setColor(Color.parseColor("#CBD5E1"));
        handleBg.setCornerRadius(dp(ctx, 99));
        handle.setBackground(handleBg);
        root.addView(handle);

        TextView tvTitle = new TextView(ctx);
        tvTitle.setText(title);
        tvTitle.setTextColor(Color.parseColor("#0F172A"));
        tvTitle.setTextSize(19);
        tvTitle.setTypeface(null, Typeface.BOLD);
        root.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(ctx);
            tvSub.setText(subtitle);
            tvSub.setTextColor(Color.parseColor("#64748B"));
            tvSub.setTextSize(13);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = dp(ctx, 3);
            tvSub.setLayoutParams(slp);
            root.addView(tvSub);
        }

        ScrollView scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        svLp.topMargin = dp(ctx, 14);
        scroll.setLayoutParams(svLp);

        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body);
        root.addView(scroll);

        dialog.setContentView(root);
        dialog.setOnShowListener(d -> {
            FrameLayout bs = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bs != null) {
                bs.setBackgroundColor(Color.TRANSPARENT);
                BottomSheetBehavior<FrameLayout> beh = BottomSheetBehavior.from(bs);
                beh.setState(BottomSheetBehavior.STATE_EXPANDED);
                beh.setSkipCollapsed(true);
            }
        });
        return new SheetHolder(dialog, body);
    }

    public static TextView makeLabel(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#475569"));
        tv.setTextSize(12);
        tv.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(ctx, 10);
        lp.bottomMargin = dp(ctx, 6);
        tv.setLayoutParams(lp);
        return tv;
    }

    public static EditText makeInput(Context ctx, String hint, String value, int inputType) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        if (value != null) et.setText(value);
        if (inputType != 0) et.setInputType(inputType);
        et.setTextColor(Color.parseColor("#0F172A"));
        et.setHintTextColor(Color.parseColor("#94A3B8"));
        et.setTextSize(14.5f);
        et.setBackgroundResource(R.drawable.bg_auth_input);
        et.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 4);
        et.setLayoutParams(lp);
        return et;
    }

    public static LinearLayout makeChoicePill(Context ctx, String text, boolean active) {
        LinearLayout pill = new LinearLayout(ctx);
        pill.setOrientation(LinearLayout.VERTICAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setClickable(true);
        pill.setFocusable(true);
        pill.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));
        styleChoicePill(ctx, pill, active);

        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(13);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextColor(active ? Color.WHITE : Color.parseColor("#334155"));
        tv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        pill.addView(tv);
        return pill;
    }

    public static void styleChoicePill(Context ctx, LinearLayout pill, boolean active) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(ctx, 14));
        if (active) {
            gd.setColors(new int[]{Color.parseColor("#60A5FA"), Color.parseColor("#3B82F6")});
            gd.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
        } else {
            gd.setColor(Color.parseColor("#F0F6FD"));
            gd.setStroke(dp(ctx, 1), Color.parseColor("#D4E5F7"));
        }
        pill.setBackground(gd);
        for (int i = 0; i < pill.getChildCount(); i++) {
            View c = pill.getChildAt(i);
            if (c instanceof TextView) {
                TextView tv = (TextView) c;
                tv.setTextColor(active ? Color.WHITE : (i == 0 ? Color.parseColor("#1E293B") : Color.parseColor("#64748B")));
            }
        }
    }

    public static LinearLayout makeButtonRow(Context ctx,
                                             String cancelText,
                                             String confirmText,
                                             Runnable onCancel,
                                             Runnable onConfirm) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(ctx, 18);
        row.setLayoutParams(rlp);

        TextView btnCancel = new TextView(ctx);
        btnCancel.setText(cancelText);
        btnCancel.setGravity(Gravity.CENTER);
        btnCancel.setTextSize(14);
        btnCancel.setTypeface(null, Typeface.BOLD);
        btnCancel.setTextColor(Color.parseColor("#475569"));
        GradientDrawable cancelBg = new GradientDrawable();
        cancelBg.setColor(Color.parseColor("#EBF4FC"));
        cancelBg.setCornerRadius(dp(ctx, 16));
        cancelBg.setStroke(dp(ctx, 1), Color.parseColor("#D4E5F7"));
        btnCancel.setBackground(cancelBg);
        btnCancel.setPadding(dp(ctx, 16), dp(ctx, 13), dp(ctx, 16), dp(ctx, 13));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.setMarginEnd(dp(ctx, 10));
        btnCancel.setLayoutParams(clp);
        btnCancel.setOnClickListener(v -> {
            if (onCancel != null) onCancel.run();
        });
        row.addView(btnCancel);

        TextView btnOk = new TextView(ctx);
        btnOk.setText(confirmText);
        btnOk.setGravity(Gravity.CENTER);
        btnOk.setTextSize(14.5f);
        btnOk.setTypeface(null, Typeface.BOLD);
        btnOk.setTextColor(Color.WHITE);
        btnOk.setBackgroundResource(R.drawable.bg_auth_primary_btn);
        btnOk.setPadding(dp(ctx, 16), dp(ctx, 13), dp(ctx, 16), dp(ctx, 13));
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f);
        btnOk.setLayoutParams(olp);
        btnOk.setOnClickListener(v -> {
            if (onConfirm != null) onConfirm.run();
        });
        row.addView(btnOk);

        return row;
    }

    public static TextView makePrimaryButton(Context ctx, String text, View.OnClickListener onClick) {
        TextView btn = new TextView(ctx);
        btn.setText(text);
        btn.setGravity(Gravity.CENTER);
        btn.setTextSize(14.5f);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setTextColor(Color.WHITE);
        btn.setBackgroundResource(R.drawable.bg_auth_primary_btn);
        btn.setPadding(dp(ctx, 16), dp(ctx, 13), dp(ctx, 16), dp(ctx, 13));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(ctx, 16);
        btn.setLayoutParams(lp);
        btn.setOnClickListener(onClick);
        return btn;
    }
}
