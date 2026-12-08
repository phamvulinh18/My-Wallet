package com.mywallet.tcp;

import com.mywallet.modules.budgets.BudgetRepository;
import com.mywallet.modules.categories.CategoryEntity;
import com.mywallet.modules.categories.CategoryRepository;
import com.mywallet.modules.currencies.CurrencyEntity;
import com.mywallet.modules.currencies.CurrencyRepository;
import com.mywallet.modules.transactions.TransactionEntity;
import com.mywallet.modules.transactionimages.TransactionImageEntity;
import com.mywallet.modules.transactionimages.TransactionImageRepository;
import com.mywallet.modules.transactions.TransactionRepository;
import com.mywallet.modules.users.UserEntity;
import com.mywallet.modules.users.UserRepository;
import com.mywallet.modules.wallets.WalletEntity;
import com.mywallet.modules.wallets.WalletRepository;
import com.mywallet.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Xử lý nghiệp vụ MySQL cho các gói tin TCP Socket từ Client Android / Desktop.
 */
@Service
public class TcpCommandProcessor {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionImageRepository imageRepository;
    private final CategoryRepository categoryRepository;
    private final CurrencyRepository currencyRepository;
    private final BudgetRepository budgetRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public TcpCommandProcessor(UserRepository userRepository,
                               WalletRepository walletRepository,
                               TransactionRepository transactionRepository,
                               TransactionImageRepository imageRepository,
                               CategoryRepository categoryRepository,
                               CurrencyRepository currencyRepository,
                               BudgetRepository budgetRepository,
                               PasswordEncoder passwordEncoder,
                               JwtService jwtService) {
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.imageRepository = imageRepository;
        this.categoryRepository = categoryRepository;
        this.currencyRepository = currencyRepository;
        this.budgetRepository = budgetRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public Map<String, Object> dbSummary() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("users", userRepository.count());
        m.put("wallets", walletRepository.count());
        m.put("transactions", transactionRepository.count());
        m.put("categories", categoryRepository.count());
        m.put("budgets", budgetRepository.count());
        return m;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> processLogin(Map<String, Object> req) {
        String identifier = str(req.get("identifier")).trim();
        String password = str(req.get("password"));
        if (identifier.isEmpty() || password.isEmpty()) {
            throw new IllegalArgumentException("Thiếu tên đăng nhập hoặc mật khẩu");
        }
        UserEntity user = userRepository.findByEmailIgnoreCase(identifier)
                .or(() -> userRepository.findByUsernameIgnoreCase(identifier))
                .orElseThrow(() -> new IllegalArgumentException("Tài khoản hoặc mật khẩu không đúng"));
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new IllegalArgumentException("Tài khoản hoặc mật khẩu không đúng");
        }
        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new IllegalArgumentException("Tài khoản đang bị khóa");
        }
        String accessToken = jwtService.generateAccessToken(user.getId(), user.getUsername(), user.getRole());
        String refreshToken = jwtService.generateRefreshToken(user.getId());

        Map<String, Object> userDto = new LinkedHashMap<>();
        userDto.put("id", user.getId());
        userDto.put("username", user.getUsername());
        userDto.put("email", user.getEmail());
        userDto.put("fullName", user.getFullName());
        userDto.put("avatarUrl", user.getAvatarUrl());
        userDto.put("defaultCurrency", user.getDefaultCurrency());
        userDto.put("appLanguage", user.getAppLanguage());
        userDto.put("voiceLanguage", user.getVoiceLanguage());
        userDto.put("onboardingCompleted", user.isOnboardingCompleted());
        userDto.put("role", user.getRole());

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("accessToken", accessToken);
        payload.put("refreshToken", refreshToken);
        payload.put("expiresIn", jwtService.getExpirationMs());
        payload.put("user", userDto);
        return payload;
    }

    public UserEntity authenticateToken(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Thiếu token xác thực phiên TCP");
        }
        Long uid = jwtService.extractUserId(token.trim());
        UserEntity user = userRepository.findById(uid)
                .orElseThrow(() -> new IllegalArgumentException("Phiên người dùng không tồn tại"));
        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new IllegalArgumentException("Tài khoản đang bị khóa");
        }
        return user;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getWallets(UserEntity user) {
        return walletRepository.findByUserIdOrderByIdAsc(user.getId()).stream()
                .map(this::walletDto)
                .toList();
    }

    @Transactional
    public List<Map<String, Object>> transferWallets(UserEntity user, Map<String, Object> req) {
        String from = str(req.get("fromWallet")).trim();
        String to = str(req.get("toWallet")).trim();
        long amount = num(req.get("amount"));
        String note = str(req.get("note")).trim();

        if (from.isEmpty() || to.isEmpty() || from.equalsIgnoreCase(to) || amount <= 0) {
            throw new IllegalArgumentException("Chọn 2 ví khác nhau và số tiền > 0");
        }
        WalletEntity src = walletRepository.findFirstByUserIdAndNameIgnoreCase(user.getId(), from)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ví nguồn: " + from));
        WalletEntity dst = walletRepository.findFirstByUserIdAndNameIgnoreCase(user.getId(), to)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ví đích: " + to));

        src.setBalance(src.getBalance() - amount);
        dst.setBalance(dst.getBalance() + amount);
        walletRepository.save(src);
        walletRepository.save(dst);

        TransactionEntity tx = new TransactionEntity();
        tx.setClientUuid("u" + user.getId() + "_tcp_" + UUID.randomUUID());
        tx.setUser(user);
        tx.setWallet(src);
        tx.setTargetWallet(dst);
        tx.setTitle(note.isEmpty() ? ("Chuyển sang " + dst.getName()) : note);
        tx.setCategoryName("Chuyển tiền");
        tx.setWalletName(src.getName());
        tx.setType("TRANSFER");
        tx.setAmount(-amount);
        tx.setTxDate(LocalDate.now(VN_ZONE).toString());
        tx.setTxTime(LocalTime.now(VN_ZONE).format(DateTimeFormatter.ofPattern("HH:mm")));
        tx.setNote("[TCP] Chuyển " + src.getName() + " -> " + dst.getName());
        transactionRepository.save(tx);

        return getWallets(user);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getTransactions(UserEntity user) {
        List<TransactionEntity> rows = transactionRepository.findByUserIdOrderByTxDateDescTxTimeDescIdDesc(user.getId());
        Map<Long, String> photoMap = new HashMap<>();
        if (!rows.isEmpty()) {
            List<Long> ids = rows.stream().map(TransactionEntity::getId).toList();
            for (TransactionImageEntity img : imageRepository.findByTransactionIdIn(ids)) {
                photoMap.putIfAbsent(img.getTransaction().getId(), img.getImageUrl());
            }
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (TransactionEntity tx : rows) {
            out.add(txDto(tx, photoMap.get(tx.getId())));
        }
        return out;
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> addOrSyncTransactions(UserEntity user, Map<String, Object> req) {
        Object txsObj = req.get("transactions");
        List<Map<String, Object>> items = new ArrayList<>();
        if (txsObj instanceof List<?> rawList) {
            for (Object item : rawList) {
                if (item instanceof Map<?, ?> m) {
                    items.add((Map<String, Object>) m);
                }
            }
        } else if (req.containsKey("title") || req.containsKey("amount")) {
            items.add(req);
        }

        int savedCount = 0;
        for (Map<String, Object> m : items) {
            String uuid = str(m.get("id")).trim();
            if (uuid.isEmpty()) uuid = UUID.randomUUID().toString();
            String scoped = uuid.startsWith("u" + user.getId() + "_") ? uuid : ("u" + user.getId() + "_" + uuid);
            if (transactionRepository.findByClientUuidAndUserId(scoped, user.getId()).isPresent()) {
                continue;
            }
            String walletName = str(m.get("wallet")).trim();
            if (walletName.isEmpty()) walletName = "Wallet";
            WalletEntity wallet = resolveOrCreateWallet(user, walletName);
            String catName = str(m.get("category")).trim();
            if (catName.isEmpty()) catName = "Khác";
            CategoryEntity cat = categoryRepository.findFirstByNameIgnoreCase(catName).orElse(null);

            long amount = num(m.get("amount"));
            TransactionEntity e = new TransactionEntity();
            e.setClientUuid(scoped);
            e.setUser(user);
            e.setWallet(wallet);
            e.setCategory(cat);
            String title = str(m.get("title")).trim();
            e.setTitle(title.isEmpty() ? catName : title);
            e.setCategoryName(catName);
            e.setWalletName(wallet.getName());
            e.setType(amount >= 0 ? "INCOME" : "EXPENSE");
            e.setAmount(amount);
            String d = str(m.get("date")).trim();
            String t = str(m.get("time")).trim();
            e.setTxDate(d.isEmpty() ? LocalDate.now(VN_ZONE).toString() : d);
            e.setTxTime(t.isEmpty() ? LocalTime.now(VN_ZONE).format(DateTimeFormatter.ofPattern("HH:mm")) : t);
            e.setLatitude(dbl(m.get("latitude")));
            e.setLongitude(dbl(m.get("longitude")));
            e.setLocationName(str(m.get("locationName")));
            String photoUri = str(m.get("photoUri")).trim();
            e.setHasReceiptPhoto(!photoUri.isEmpty() || Boolean.TRUE.equals(m.get("hasReceiptPhoto")));
            e.setNote(str(m.get("note")));
            e = transactionRepository.save(e);

            wallet.setBalance(wallet.getBalance() + amount);
            walletRepository.save(wallet);

            if (!photoUri.isEmpty()) {
                TransactionImageEntity img = new TransactionImageEntity();
                img.setTransaction(e);
                img.setImageUrl(photoUri);
                imageRepository.save(img);
            }
            savedCount++;
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("synced", savedCount);
        res.put("transactions", getTransactions(user));
        return res;
    }

    private WalletEntity resolveOrCreateWallet(UserEntity user, String name) {
        return walletRepository.findFirstByUserIdAndNameIgnoreCase(user.getId(), name)
                .orElseGet(() -> {
                    CurrencyEntity vnd = currencyRepository.findByCodeIgnoreCase("VND").orElseThrow();
                    WalletEntity w = new WalletEntity();
                    w.setUser(user);
                    w.setCurrency(vnd);
                    w.setName(name);
                    w.setWalletType("Bank".equalsIgnoreCase(name) ? "BANK" : "CASH");
                    w.setBalance(0L);
                    return walletRepository.save(w);
                });
    }

    private Map<String, Object> walletDto(WalletEntity w) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", w.getId());
        m.put("name", w.getName());
        m.put("walletType", w.getWalletType());
        m.put("balance", w.getBalance());
        m.put("currencyCode", w.getCurrency().getCode());
        return m;
    }

    private Map<String, Object> txDto(TransactionEntity tx, String photoUri) {
        String prefix = "u" + tx.getUser().getId() + "_";
        String cleanId = tx.getClientUuid().startsWith(prefix)
                ? tx.getClientUuid().substring(prefix.length())
                : tx.getClientUuid();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", cleanId);
        m.put("serverId", tx.getId());
        m.put("title", tx.getTitle());
        m.put("category", tx.getCategoryName());
        m.put("wallet", tx.getWalletName());
        m.put("time", tx.getTxTime());
        m.put("date", tx.getTxDate());
        m.put("amount", tx.getAmount());
        m.put("hasReceiptPhoto", tx.isHasReceiptPhoto());
        m.put("latitude", tx.getLatitude());
        m.put("longitude", tx.getLongitude());
        m.put("locationName", tx.getLocationName());
        m.put("photoUri", photoUri);
        m.put("note", tx.getNote());
        return m;
    }

    private String str(Object o) { return o == null ? "" : String.valueOf(o); }

    private long num(Object o) {
        if (o instanceof Number n) return n.longValue();
        try { return o == null ? 0L : Long.parseLong(String.valueOf(o).trim()); } catch (Exception e) { return 0L; }
    }

    private double dbl(Object o) {
        if (o instanceof Number n) return n.doubleValue();
        try { return o == null ? 0.0 : Double.parseDouble(String.valueOf(o).trim()); } catch (Exception e) { return 0.0; }
    }
}
