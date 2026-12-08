package com.mywallet.admin.controller;

import com.mywallet.admin.service.ServerMonitorService;
import com.mywallet.common.ApiException;
import com.mywallet.common.ApiResponse;
import com.mywallet.modules.budgets.BudgetRepository;
import com.mywallet.modules.categories.CategoryEntity;
import com.mywallet.modules.categories.CategoryRepository;
import com.mywallet.modules.currencies.CurrencyEntity;
import com.mywallet.modules.currencies.CurrencyRepository;
import com.mywallet.modules.notifications.NotificationEntity;
import com.mywallet.modules.notifications.NotificationRepository;
import com.mywallet.modules.reviews.ReviewRepository;
import com.mywallet.modules.transactions.TransactionEntity;
import com.mywallet.modules.transactions.TransactionRepository;
import com.mywallet.modules.users.UserEntity;
import com.mywallet.modules.users.UserRepository;
import com.mywallet.modules.wallets.WalletEntity;
import com.mywallet.modules.wallets.WalletRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.lang.management.ManagementFactory;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminApiController {

    private static final Logger log = LoggerFactory.getLogger(AdminApiController.class);
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final CategoryRepository categoryRepository;
    private final CurrencyRepository currencyRepository;
    private final BudgetRepository budgetRepository;
    private final NotificationRepository notificationRepository;
    private final ReviewRepository reviewRepository;
    private final PasswordEncoder passwordEncoder;
    private final ServerMonitorService monitorService;

    public AdminApiController(UserRepository userRepository,
                              WalletRepository walletRepository,
                              TransactionRepository transactionRepository,
                              CategoryRepository categoryRepository,
                              CurrencyRepository currencyRepository,
                              BudgetRepository budgetRepository,
                              NotificationRepository notificationRepository,
                              ReviewRepository reviewRepository,
                              PasswordEncoder passwordEncoder,
                              ServerMonitorService monitorService) {
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.categoryRepository = categoryRepository;
        this.currencyRepository = currencyRepository;
        this.budgetRepository = budgetRepository;
        this.notificationRepository = notificationRepository;
        this.reviewRepository = reviewRepository;
        this.passwordEncoder = passwordEncoder;
        this.monitorService = monitorService;
    }

    public static class CreateUserRequest {
        public String username;
        public String email;
        public String password;
        public String fullName;
        public String role;
    }

    public static class StatusUpdateRequest {
        public String status;
    }

    public static class RoleUpdateRequest {
        public String role;
    }

    public static class NotifyRequest {
        public String title;
        public String content;
    }

    public static class CategoryUpsertRequest {
        public String name;
        public String type;
        public String iconKey;
        public String colorHex;
        public Boolean isSystem;
    }

    // =========================================================================
    // 1. TỔNG QUAN SERVER & MÔ HÌNH CLIENT-TO-SERVER
    // =========================================================================

    @GetMapping("/overview")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Map<String, Object>>> overview() {
        List<UserEntity> users = userRepository.findAll();
        long activeUsers = users.stream().filter(u -> "ACTIVE".equalsIgnoreCase(u.getStatus())).count();
        long adminUsers = users.stream().filter(u -> "ADMIN".equalsIgnoreCase(u.getRole())).count();

        List<ServerMonitorService.ClientConnection> conns = monitorService.getConnectionsSnapshot();
        long onlineClients = conns.stream().filter(c -> "ONLINE".equals(c.state)).count();

        Runtime rt = Runtime.getRuntime();
        long usedMemMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        long maxMemMb = rt.maxMemory() / (1024 * 1024);
        long uptimeSec = ManagementFactory.getRuntimeMXBean().getUptime() / 1000L;

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("serverName", "Hệ thống Quản lý Tài chính");
        m.put("serverPort", 8888);
        m.put("database", "Hoạt động ổn định");
        m.put("architecture", "Ứng dụng & Web ↔ Máy chủ xử lý ↔ Lưu trữ an toàn");
        m.put("uptimeSeconds", uptimeSec);
        m.put("memoryUsedMb", usedMemMb);
        m.put("memoryMaxMb", maxMemMb);
        m.put("totalRequests", monitorService.getTotalRequests());
        m.put("totalUsers", users.size());
        m.put("activeUsers", activeUsers);
        m.put("adminUsers", adminUsers);
        m.put("totalTransactions", transactionRepository.count());
        m.put("totalWallets", walletRepository.count());
        m.put("totalCategories", categoryRepository.count());
        m.put("totalBudgets", budgetRepository.count());
        m.put("totalReviews", reviewRepository.count());
        m.put("onlineClients", onlineClients);
        m.put("trackedClients", conns.size());
        return ResponseEntity.ok(ApiResponse.ok("Tổng quan hệ thống", m));
    }

    // =========================================================================
    // 2. QUẢN LÝ NGƯỜI DÙNG (ALL USERS)
    // =========================================================================

    @GetMapping("/users")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> listUsers() {
        List<UserEntity> users = userRepository.findAll();
        Map<Long, Integer> txCountMap = new HashMap<>();
        for (TransactionEntity tx : transactionRepository.findAll()) {
            Long uid = tx.getUser().getId();
            txCountMap.put(uid, txCountMap.getOrDefault(uid, 0) + 1);
        }
        Map<Long, Integer> walletCountMap = new HashMap<>();
        Map<Long, Long> balanceSumMap = new HashMap<>();
        for (WalletEntity w : walletRepository.findAll()) {
            Long uid = w.getUser().getId();
            walletCountMap.put(uid, walletCountMap.getOrDefault(uid, 0) + 1);
            balanceSumMap.put(uid, balanceSumMap.getOrDefault(uid, 0L) + w.getBalance());
        }

        List<Map<String, Object>> out = new ArrayList<>();
        for (UserEntity u : users) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("username", u.getUsername());
            m.put("email", u.getEmail());
            m.put("fullName", u.getFullName());
            m.put("avatarUrl", u.getAvatarUrl());
            m.put("role", u.getRole());
            m.put("status", u.getStatus());
            m.put("defaultCurrency", u.getDefaultCurrency());
            m.put("onboardingCompleted", u.isOnboardingCompleted());
            m.put("walletCount", walletCountMap.getOrDefault(u.getId(), 0));
            m.put("totalBalance", balanceSumMap.getOrDefault(u.getId(), 0L));
            m.put("txCount", txCountMap.getOrDefault(u.getId(), 0));
            m.put("createdAt", u.getCreatedAt() != null ? DT_FMT.format(u.getCreatedAt()) : "");
            out.add(m);
        }
        out.sort((a, b) -> Long.compare((Long) a.get("id"), (Long) b.get("id")));
        return ResponseEntity.ok(ApiResponse.ok("Danh sách tài khoản", out));
    }

    @PostMapping("/users")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> createUser(
            @AuthenticationPrincipal UserEntity admin,
            @RequestBody CreateUserRequest req) {
        if (req == null || req.username == null || req.username.isBlank()
                || req.email == null || req.email.isBlank()
                || req.password == null || req.password.length() < 6) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_USER", "Cần username, email và mật khẩu >= 6 ký tự");
        }
        String cleanUser = req.username.trim();
        String cleanEmail = req.email.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByUsernameIgnoreCase(cleanUser)) {
            throw new ApiException(HttpStatus.CONFLICT, "USERNAME_EXISTS", "Tên đăng nhập đã tồn tại");
        }
        if (userRepository.existsByEmailIgnoreCase(cleanEmail)) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_EXISTS", "Email đã tồn tại");
        }

        String role = ("ADMIN".equalsIgnoreCase(req.role)) ? "ADMIN" : "USER";
        UserEntity u = new UserEntity();
        u.setUsername(cleanUser);
        u.setEmail(cleanEmail);
        u.setPasswordHash(passwordEncoder.encode(req.password));
        u.setFullName((req.fullName != null && !req.fullName.isBlank()) ? req.fullName.trim() : cleanUser);
        u.setRole(role);
        u.setStatus("ACTIVE");
        u.setOnboardingCompleted(true);
        u = userRepository.save(u);

        CurrencyEntity vnd = currencyRepository.findByCodeIgnoreCase("VND").orElse(null);
        if (vnd != null) {
            WalletEntity cash = new WalletEntity();
            cash.setUser(u);
            cash.setCurrency(vnd);
            cash.setName("Wallet");
            cash.setWalletType("CASH");
            cash.setBalance(0L);
            walletRepository.save(cash);

            WalletEntity bank = new WalletEntity();
            bank.setUser(u);
            bank.setCurrency(vnd);
            bank.setName("Bank");
            bank.setWalletType("BANK");
            bank.setBalance(0L);
            walletRepository.save(bank);
        }

        log.info("[ADMIN @{}] Created user @{} (role={})", admin.getUsername(), u.getUsername(), role);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("id", u.getId());
        res.put("username", u.getUsername());
        res.put("role", u.getRole());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Đã tạo tài khoản @" + u.getUsername(), res));
    }

    @PutMapping("/users/{id}/status")
    @Transactional
    public ResponseEntity<ApiResponse<Object>> updateUserStatus(
            @AuthenticationPrincipal UserEntity admin,
            @PathVariable Long id,
            @RequestBody StatusUpdateRequest req) {
        if (admin.getId().equals(id)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SELF_ACTION", "Không thể khóa chính tài khoản đang đăng nhập");
        }
        UserEntity target = userRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Không tìm thấy người dùng"));
        String nextStatus = (req != null && "LOCKED".equalsIgnoreCase(req.status)) ? "LOCKED" : "ACTIVE";
        target.setStatus(nextStatus);
        userRepository.save(target);
        log.warn("[ADMIN @{}] Changed status of @{} -> {}", admin.getUsername(), target.getUsername(), nextStatus);
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật trạng thái @" + target.getUsername() + ": " + nextStatus, null));
    }

    @PutMapping("/users/{id}/role")
    @Transactional
    public ResponseEntity<ApiResponse<Object>> updateUserRole(
            @AuthenticationPrincipal UserEntity admin,
            @PathVariable Long id,
            @RequestBody RoleUpdateRequest req) {
        if (admin.getId().equals(id)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SELF_ACTION", "Không thể đổi quyền của chính tài khoản đang đăng nhập");
        }
        UserEntity target = userRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Không tìm thấy người dùng"));
        String nextRole = (req != null && "ADMIN".equalsIgnoreCase(req.role)) ? "ADMIN" : "USER";
        target.setRole(nextRole);
        userRepository.save(target);
        log.info("[ADMIN @{}] Changed role of @{} -> {}", admin.getUsername(), target.getUsername(), nextRole);
        return ResponseEntity.ok(ApiResponse.ok("Đã phân quyền @" + target.getUsername() + ": " + nextRole, null));
    }

    @PostMapping("/users/{id}/notify")
    @Transactional
    public ResponseEntity<ApiResponse<Object>> notifyUser(
            @AuthenticationPrincipal UserEntity admin,
            @PathVariable Long id,
            @RequestBody NotifyRequest req) {
        if (req == null || req.title == null || req.title.isBlank() || req.content == null || req.content.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_NOTIF", "Nhập tiêu đề và nội dung thông báo");
        }
        UserEntity target = userRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Không tìm thấy người dùng"));
        NotificationEntity n = new NotificationEntity();
        n.setUser(target);
        n.setTitle(req.title.trim());
        n.setContent(req.content.trim());
        n.setRead(false);
        notificationRepository.save(n);
        log.info("[ADMIN @{}] Sent notification to @{}: {}", admin.getUsername(), target.getUsername(), req.title.trim());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Đã gửi thông báo tới @" + target.getUsername(), null));
    }

    @DeleteMapping("/users/{id}")
    @Transactional
    public ResponseEntity<ApiResponse<Object>> deleteUser(
            @AuthenticationPrincipal UserEntity admin,
            @PathVariable Long id) {
        if (admin.getId().equals(id)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SELF_ACTION", "Không thể xóa chính tài khoản đang đăng nhập");
        }
        UserEntity target = userRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Không tìm thấy người dùng"));

        List<TransactionEntity> userTxs = transactionRepository.findByUserIdOrderByTxDateDescTxTimeDescIdDesc(id);
        if (!userTxs.isEmpty()) {
            transactionRepository.deleteAll(userTxs);
            transactionRepository.flush();
        }
        String deletedUsername = target.getUsername();
        userRepository.delete(target);
        monitorService.removeConnectionsByUserId(id);
        log.warn("[ADMIN @{}] Deleted user @{} (id={})", admin.getUsername(), deletedUsername, id);
        return ResponseEntity.ok(ApiResponse.ok("Đã xóa tài khoản @" + deletedUsername, null));
    }

    // =========================================================================
    // 3. QUẢN LÝ TẤT CẢ DANH MỤC (ALL CATEGORIES)
    // =========================================================================

    @GetMapping("/categories")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> listAllCategories() {
        List<CategoryEntity> list = categoryRepository.findAllByOrderByIdAsc();
        List<Map<String, Object>> out = new ArrayList<>();
        for (CategoryEntity c : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("name", c.getName());
            m.put("type", c.getType());
            m.put("iconKey", c.getIconKey());
            m.put("colorHex", c.getColorHex());
            m.put("isSystem", c.isSystem());
            m.put("ownerUsername", c.getUser() != null ? c.getUser().getUsername() : "SYSTEM");
            out.add(m);
        }
        return ResponseEntity.ok(ApiResponse.ok("Toàn bộ danh mục hệ thống & người dùng", out));
    }

    @PostMapping("/categories")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> createCategory(
            @AuthenticationPrincipal UserEntity admin,
            @RequestBody CategoryUpsertRequest req) {
        if (req == null || req.name == null || req.name.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CATEGORY", "Vui lòng nhập tên danh mục");
        }
        CategoryEntity c = new CategoryEntity();
        c.setName(req.name.trim());
        c.setType("INCOME".equalsIgnoreCase(req.type) ? "INCOME" : "EXPENSE");
        c.setIconKey((req.iconKey != null && !req.iconKey.isBlank()) ? req.iconKey.trim() : "more");
        c.setColorHex((req.colorHex != null && !req.colorHex.isBlank()) ? req.colorHex.trim() : "#3B82F6");
        boolean sys = req.isSystem == null || req.isSystem;
        c.setSystem(sys);
        if (!sys) c.setUser(admin);
        c = categoryRepository.save(c);
        log.info("[ADMIN @{}] Created category '{}' ({})", admin.getUsername(), c.getName(), c.getType());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Đã thêm danh mục", catDto(c)));
    }

    @PutMapping("/categories/{id}")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateCategory(
            @AuthenticationPrincipal UserEntity admin,
            @PathVariable Long id,
            @RequestBody CategoryUpsertRequest req) {
        CategoryEntity c = categoryRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CATEGORY_NOT_FOUND", "Không tìm thấy danh mục"));
        if (req.name != null && !req.name.isBlank()) c.setName(req.name.trim());
        if (req.type != null && !req.type.isBlank()) {
            c.setType("INCOME".equalsIgnoreCase(req.type) ? "INCOME" : "EXPENSE");
        }
        if (req.iconKey != null && !req.iconKey.isBlank()) c.setIconKey(req.iconKey.trim());
        if (req.colorHex != null && !req.colorHex.isBlank()) c.setColorHex(req.colorHex.trim());
        if (req.isSystem != null) c.setSystem(req.isSystem);
        c = categoryRepository.save(c);
        log.info("[ADMIN @{}] Updated category id={} -> '{}'", admin.getUsername(), id, c.getName());
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật danh mục", catDto(c)));
    }

    @DeleteMapping("/categories/{id}")
    @Transactional
    public ResponseEntity<ApiResponse<Object>> deleteCategory(
            @AuthenticationPrincipal UserEntity admin,
            @PathVariable Long id) {
        CategoryEntity c = categoryRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CATEGORY_NOT_FOUND", "Không tìm thấy danh mục"));
        String name = c.getName();
        categoryRepository.delete(c);
        log.warn("[ADMIN @{}] Deleted category id={} ('{}')", admin.getUsername(), id, name);
        return ResponseEntity.ok(ApiResponse.ok("Đã xóa danh mục '" + name + "'", null));
    }

    private Map<String, Object> catDto(CategoryEntity c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("name", c.getName());
        m.put("type", c.getType());
        m.put("iconKey", c.getIconKey());
        m.put("colorHex", c.getColorHex());
        m.put("isSystem", c.isSystem());
        m.put("ownerUsername", c.getUser() != null ? c.getUser().getUsername() : "SYSTEM");
        return m;
    }

    // =========================================================================
    // 4. GIÁM SÁT KẾT NỐI CLIENT-TO-SERVER & SERVER LOGS
    // =========================================================================

    @GetMapping("/connections")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<ServerMonitorService.ClientConnection>>> connections() {
        syncUserAvatarsToMonitor();
        return ResponseEntity.ok(ApiResponse.ok("Danh sách client kết nối tới server", monitorService.getConnectionsSnapshot()));
    }

    @PostMapping("/connections/{connectionId}/kick")
    @Transactional
    public ResponseEntity<ApiResponse<Object>> kickConnection(
            @AuthenticationPrincipal UserEntity admin,
            @PathVariable String connectionId) {
        Optional<ServerMonitorService.ClientConnection> found = monitorService.findByConnectionId(connectionId);
        if (found.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "CONN_NOT_FOUND", "Không tìm thấy kết nối");
        }
        ServerMonitorService.ClientConnection conn = found.get();
        if (conn.userId != null && conn.userId.equals(admin.getId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SELF_KICK", "Không thể tự ngắt phiên quản trị của chính mình");
        }
        if (conn.userId != null) {
            userRepository.findById(conn.userId).ifPresent(u -> {
                u.setStatus("LOCKED");
                userRepository.save(u);
            });
        }
        monitorService.removeConnectionById(connectionId);
        log.warn("[ADMIN @{}] Kicked & locked client connection {} (@{}, ip={})",
                admin.getUsername(), connectionId, conn.username, conn.clientIp);
        return ResponseEntity.ok(ApiResponse.ok("Đã ngắt & khóa phiên của @" + conn.username, null));
    }

    @GetMapping("/logs")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<ServerMonitorService.LogEntry>>> logs(
            @RequestParam(defaultValue = "ALL") String level,
            @RequestParam(defaultValue = "") String q) {
        syncUserAvatarsToMonitor();
        return ResponseEntity.ok(ApiResponse.ok("Server live logs", monitorService.getLogs(level, q)));
    }

    private void syncUserAvatarsToMonitor() {
        for (UserEntity u : userRepository.findAll()) {
            if (u.getAvatarUrl() != null && !u.getAvatarUrl().isBlank()) {
                monitorService.registerUserAvatar(u.getUsername(), u.getAvatarUrl());
            }
        }
    }

    @DeleteMapping("/logs")
    public ResponseEntity<ApiResponse<Object>> clearLogs(@AuthenticationPrincipal UserEntity admin) {
        monitorService.clearLogs();
        log.info("[ADMIN @{}] Cleared live server log buffer", admin.getUsername());
        return ResponseEntity.ok(ApiResponse.ok("Đã xóa buffer log tạm thời", null));
    }
}
