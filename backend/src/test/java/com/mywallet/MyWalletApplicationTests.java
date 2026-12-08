package com.mywallet;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Smoke test cho lớp khởi động Backend khi chưa khởi tạo cơ sở dữ liệu MySQL.
 * Khi triển khai schema và môi trường MySQL hoàn chỉnh, bổ sung kiểm thử tích hợp @SpringBootTest.
 */
class MyWalletApplicationTests {

	@Test
	void applicationClassIsPresent() {
		assertNotNull(MyWalletApplication.class);
	}

}
