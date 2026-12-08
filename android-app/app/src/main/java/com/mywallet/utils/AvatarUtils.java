package com.mywallet.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.util.Base64;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import com.google.android.material.imageview.ShapeableImageView;
import com.google.android.material.shape.CornerFamily;
import com.google.android.material.shape.ShapeAppearanceModel;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Locale;

/**
 * Xử lý nén/mã hóa ảnh đại diện sang Data URL (Base64 gọn nhẹ ~20KB)
 * và hiển thị đồng nhất trên Trang chủ, Hồ sơ, Web Admin và Log.
 */
public final class AvatarUtils {

    private static final LruCache<String, Bitmap> BITMAP_CACHE = new LruCache<>(32);

    private AvatarUtils() {}

    public static String encodeUriToDataUrl(Context context, Uri uri) {
        if (context == null || uri == null) return null;
        try (InputStream boundsStream = context.getContentResolver().openInputStream(uri)) {
            if (boundsStream == null) return null;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(boundsStream, null, opts);

            int maxDim = Math.max(opts.outWidth, opts.outHeight);
            int sample = 1;
            while (maxDim / sample > 512) {
                sample *= 2;
            }

            try (InputStream imgStream = context.getContentResolver().openInputStream(uri)) {
                if (imgStream == null) return null;
                BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
                decodeOpts.inSampleSize = sample;
                Bitmap decoded = BitmapFactory.decodeStream(imgStream, null, decodeOpts);
                if (decoded == null) return null;

                int size = Math.min(decoded.getWidth(), decoded.getHeight());
                int x = Math.max(0, (decoded.getWidth() - size) / 2);
                int y = Math.max(0, (decoded.getHeight() - size) / 2);
                Bitmap square = Bitmap.createBitmap(decoded, x, y, size, size);
                if (square != decoded) decoded.recycle();

                Bitmap scaled = Bitmap.createScaledBitmap(square, 256, 256, true);
                if (scaled != square) square.recycle();

                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, baos);
                scaled.recycle();
                return "data:image/jpeg;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
            }
        } catch (Exception ignored) {
            return null;
        }
    }

    public static Bitmap decodeAvatarBitmap(Context context, String avatarStr) {
        if (avatarStr == null || avatarStr.trim().isEmpty()) return null;
        String key = Integer.toHexString(avatarStr.hashCode()) + "_" + avatarStr.length();
        Bitmap cached = BITMAP_CACHE.get(key);
        if (cached != null && !cached.isRecycled()) return cached;

        Bitmap bmp = null;
        try {
            String clean = avatarStr.trim();
            if (clean.startsWith("data:image/")) {
                int comma = clean.indexOf(',');
                if (comma > 0) {
                    byte[] bytes = Base64.decode(clean.substring(comma + 1), Base64.DEFAULT);
                    bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                }
            } else if ((clean.startsWith("content://") || clean.startsWith("file://")) && context != null) {
                try (InputStream is = context.getContentResolver().openInputStream(Uri.parse(clean))) {
                    if (is != null) {
                        bmp = BitmapFactory.decodeStream(is);
                    }
                }
            }
        } catch (Exception ignored) {
        }

        if (bmp != null) {
            BITMAP_CACHE.put(key, bmp);
        }
        return bmp;
    }

    public static boolean bindAvatar(Context context,
                                     ImageView iv,
                                     String avatarStr,
                                     int fallbackRes,
                                     int fallbackTintColor,
                                     int fallbackPaddingDp) {
        if (iv == null) return false;
        Bitmap bmp = decodeAvatarBitmap(context, avatarStr);
        if (bmp != null) {
            iv.setPadding(0, 0, 0, 0);
            iv.clearColorFilter();
            iv.setImageTintList(null);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(bmp);
            return true;
        }
        int padPx = Math.round(fallbackPaddingDp * context.getResources().getDisplayMetrics().density);
        iv.setPadding(padPx, padPx, padPx, padPx);
        iv.setImageResource(fallbackRes);
        if (fallbackTintColor != 0) {
            iv.setColorFilter(fallbackTintColor);
        } else {
            iv.clearColorFilter();
        }
        return false;
    }

    public static View makeAdminAvatarView(Context context,
                                           String avatarStr,
                                           String username,
                                           String fallbackBgHex,
                                           int sizeDp) {
        int sizePx = Math.round(sizeDp * context.getResources().getDisplayMetrics().density);
        Bitmap bmp = decodeAvatarBitmap(context, avatarStr);
        if (bmp != null) {
            ShapeableImageView img = new ShapeableImageView(context);
            img.setLayoutParams(new android.widget.LinearLayout.LayoutParams(sizePx, sizePx));
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            img.setShapeAppearanceModel(ShapeAppearanceModel.builder()
                    .setAllCorners(CornerFamily.ROUNDED, sizePx / 2f)
                    .build());
            img.setStrokeColor(android.content.res.ColorStateList.valueOf(Color.parseColor("#D4E5F7")));
            img.setStrokeWidth(Math.round(1.5f * context.getResources().getDisplayMetrics().density));
            img.setImageBitmap(bmp);
            return img;
        }

        String ch = (username != null && !username.isEmpty())
                ? ("guest".equalsIgnoreCase(username) ? "K" : username.substring(0, 1).toUpperCase(Locale.ROOT))
                : "U";
        TextView av = new TextView(context);
        av.setText(ch);
        av.setTextColor(Color.WHITE);
        av.setTextSize(sizeDp <= 28 ? 11 : 14);
        av.setTypeface(null, Typeface.BOLD);
        av.setGravity(Gravity.CENTER);
        av.setLayoutParams(new android.widget.LinearLayout.LayoutParams(sizePx, sizePx));
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(Color.parseColor(fallbackBgHex));
        av.setBackground(gd);
        return av;
    }
}
