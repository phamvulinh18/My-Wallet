package com.mywallet.modules.budgets;

import com.mywallet.common.ApiException;
import com.mywallet.common.ApiResponse;
import com.mywallet.modules.categories.CategoryEntity;
import com.mywallet.modules.categories.CategoryRepository;
import com.mywallet.modules.users.UserEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/budgets")
public class BudgetController {

    private final BudgetRepository budgetRepository;
    private final CategoryRepository categoryRepository;

    public BudgetController(BudgetRepository budgetRepository, CategoryRepository categoryRepository) {
        this.budgetRepository = budgetRepository;
        this.categoryRepository = categoryRepository;
    }

    public static class UpsertBudgetRequest {
        public String categoryName;
        public long limitAmount;
        public String periodType;
        public String startDate;
        public String endDate;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> list(@AuthenticationPrincipal UserEntity user) {
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Chưa đăng nhập");
        }
        List<Map<String, Object>> items = budgetRepository.findByUserIdOrderByIdAsc(user.getId())
                .stream().map(this::toDto).toList();
        return ResponseEntity.ok(ApiResponse.ok("Danh sách ngân sách", items));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> upsert(
            @AuthenticationPrincipal UserEntity user,
            @RequestBody UpsertBudgetRequest req) {
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Chưa đăng nhập");
        }
        if (req == null || req.categoryName == null || req.categoryName.isBlank() || req.limitAmount <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_BUDGET", "Chọn danh mục và hạn mức > 0");
        }
        String cleanName = req.categoryName.trim();
        CategoryEntity category = categoryRepository.findFirstByNameIgnoreCase(cleanName)
                .orElseGet(() -> {
                    CategoryEntity c = new CategoryEntity();
                    c.setUser(user);
                    c.setName(cleanName);
                    c.setType("EXPENSE");
                    c.setIconKey("more");
                    c.setColorHex("#3B82F6");
                    c.setSystem(false);
                    return categoryRepository.save(c);
                });

        LocalDate now = LocalDate.now();
        String sDate = (req.startDate != null && !req.startDate.isBlank()) ? req.startDate : now.withDayOfMonth(1).toString();
        String eDate = (req.endDate != null && !req.endDate.isBlank()) ? req.endDate : now.withDayOfMonth(now.lengthOfMonth()).toString();

        BudgetEntity budget = budgetRepository.findFirstByUserIdAndCategoryId(user.getId(), category.getId())
                .orElseGet(BudgetEntity::new);
        budget.setUser(user);
        budget.setCategory(category);
        budget.setLimitAmount(req.limitAmount);
        budget.setPeriodType((req.periodType != null && !req.periodType.isBlank()) ? req.periodType : "MONTH");
        budget.setStartDate(sDate);
        budget.setEndDate(eDate);
        budget = budgetRepository.save(budget);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Đã lưu ngân sách", toDto(budget)));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<ApiResponse<Object>> delete(@AuthenticationPrincipal UserEntity user, @PathVariable Long id) {
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Chưa đăng nhập");
        }
        budgetRepository.findById(id).ifPresent(b -> {
            if (b.getUser().getId().equals(user.getId())) {
                budgetRepository.delete(b);
            }
        });
        return ResponseEntity.ok(ApiResponse.ok("Đã xóa ngân sách", null));
    }

    private Map<String, Object> toDto(BudgetEntity b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", b.getId());
        m.put("categoryName", b.getCategory().getName());
        m.put("colorHex", b.getCategory().getColorHex());
        m.put("limitAmount", b.getLimitAmount());
        m.put("periodType", b.getPeriodType());
        m.put("startDate", b.getStartDate());
        m.put("endDate", b.getEndDate());
        return m;
    }
}
