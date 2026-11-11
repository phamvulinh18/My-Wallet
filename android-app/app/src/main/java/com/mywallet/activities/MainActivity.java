package com.mywallet.activities;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.mywallet.R;

/**
 * Activity khởi tạo tối thiểu cho cấu trúc ứng dụng My Wallet.
 * Các màn hình nghiệp vụ sẽ được triển khai ở giai đoạn tiếp theo.
 */
public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
    }
}

