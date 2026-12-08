package com.mywallet.modules.wallets;

import com.mywallet.common.ApiException;
import com.mywallet.common.ApiResponse;
import com.mywallet.modules.currencies.CurrencyEntity;
import com.mywallet.modules.currencies.CurrencyRepository;
import com.mywallet.modules.transactions.TransactionEntity;
import com.mywallet.modules.transactions.TransactionRepository;
import com.mywallet.modules.users.UserEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/wallets")
public class WalletController {

    private final WalletRepository walletRepository;
    private final CurrencyRepository currencyRepository;
    private final TransactionRepository transactionRepository;

    public WalletController(WalletRepository walletRepository,
                            CurrencyRepository currencyRepository,
                            TransactionRepository transactionRepository) {
        this.walletRepository = walletRepository;
        this.currencyRepository = currencyRepository;
        this.transactionRepository = transactionRepository;
    }

    public static class CreateWalletRequest {
        public String name;
        public String walletType;
        public long initialBalance;
        public String currencyCode;
    }

    public static class TransferRequest {
        public String fromWallet;
        public String toWallet;
        public long amount;
        public String note;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> listMyWallets(@AuthenticationPrincipal UserEntity user) {
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Chưa đăng nhập");
        }
        List<Map<String, Object>> items = walletRepository.findByUserIdOrderByIdAsc(user.getId())
                .stream()
                .map(this::toDto)
                .toList();
        return ResponseEntity.ok(ApiResponse.ok("Danh sách ví tiền", items));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> createWallet(
            @AuthenticationPrincipal UserEntity user,
            @RequestBody CreateWalletRequest req) {
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Chưa đăng nhập");
        }
        String cleanName = (req != null && req.name != null) ? req.name.trim() : "";
        if (cleanName.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_WALLET", "Vui lòng nhập tên ví");
        }
        if (walletRepository.findFirstByUserIdAndNameIgnoreCase(user.getId(), cleanName).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "WALLET_EXISTS", "Ví '" + cleanName + "' đã tồn tại");
        }
        String code = (req.currencyCode != null && !req.currencyCode.isBlank()) ? req.currencyCode.trim().toUpperCase() : "VND";
        CurrencyEntity currency = currencyRepository.findByCodeIgnoreCase(code)
                .orElseGet(() -> currencyRepository.findByCodeIgnoreCase("VND").orElseThrow());

        WalletEntity wallet = new WalletEntity();
        wallet.setUser(user);
        wallet.setCurrency(currency);
        wallet.setName(cleanName);
        wallet.setWalletType((req.walletType != null && !req.walletType.isBlank()) ? req.walletType.trim().toUpperCase() : "EWALLET");
        wallet.setBalance(req.initialBalance);
        wallet = walletRepository.save(wallet);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Đã tạo ví mới", toDto(wallet)));
    }

    @PostMapping("/transfer")
    @Transactional
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> transferBetweenWallets(
            @AuthenticationPrincipal UserEntity user,
            @RequestBody TransferRequest req) {
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Chưa đăng nhập");
        }
        if (req == null || req.amount <= 0 || req.fromWallet == null || req.toWallet == null
                || req.fromWallet.equalsIgnoreCase(req.toWallet)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TRANSFER", "Vui lòng chọn 2 ví khác nhau và số tiền > 0");
        }

        WalletEntity src = walletRepository.findFirstByUserIdAndNameIgnoreCase(user.getId(), req.fromWallet.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "WALLET_NOT_FOUND", "Không tìm thấy ví nguồn"));
        WalletEntity dst = walletRepository.findFirstByUserIdAndNameIgnoreCase(user.getId(), req.toWallet.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "WALLET_NOT_FOUND", "Không tìm thấy ví đích"));

        src.setBalance(src.getBalance() - req.amount);
        dst.setBalance(dst.getBalance() + req.amount);
        walletRepository.save(src);
        walletRepository.save(dst);

        String today = LocalDate.now().toString();
        String nowTime = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        String label = (req.note != null && !req.note.isBlank()) ? req.note.trim() : ("Chuyển sang " + dst.getName());

        TransactionEntity tx = new TransactionEntity();
        tx.setClientUuid("u" + user.getId() + "_tr_" + UUID.randomUUID());
        tx.setUser(user);
        tx.setWallet(src);
        tx.setTargetWallet(dst);
        tx.setTitle(label);
        tx.setCategoryName("Chuyển tiền");
        tx.setWalletName(src.getName());
        tx.setType("TRANSFER");
        tx.setAmount(-req.amount);
        tx.setTxDate(today);
        tx.setTxTime(nowTime);
        tx.setNote("Chuyển " + req.fromWallet + " -> " + req.toWallet);
        transactionRepository.save(tx);

        return ResponseEntity.ok(ApiResponse.ok("Chuyển tiền thành công",
                walletRepository.findByUserIdOrderByIdAsc(user.getId()).stream().map(this::toDto).toList()));
    }

    private Map<String, Object> toDto(WalletEntity w) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", w.getId());
        m.put("name", w.getName());
        m.put("walletType", w.getWalletType());
        m.put("balance", w.getBalance());
        m.put("currencyCode", w.getCurrency().getCode());
        return m;
    }
}
