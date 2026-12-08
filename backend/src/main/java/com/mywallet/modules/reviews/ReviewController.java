package com.mywallet.modules.reviews;

import com.mywallet.common.ApiException;
import com.mywallet.common.ApiResponse;
import com.mywallet.modules.users.UserEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/reviews")
public class ReviewController {

    private final ReviewRepository reviewRepository;

    public ReviewController(ReviewRepository reviewRepository) {
        this.reviewRepository = reviewRepository;
    }

    public static class CreateReviewRequest {
        public int rating;
        public String comment;
    }

    @GetMapping("/mine")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> listMine(@AuthenticationPrincipal UserEntity user) {
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Chưa đăng nhập");
        }
        List<Map<String, Object>> items = reviewRepository.findByUserIdOrderByIdDesc(user.getId())
                .stream()
                .map(r -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", r.getId());
                    m.put("rating", r.getRating());
                    m.put("comment", r.getComment());
                    m.put("adminReply", r.getAdminReply());
                    m.put("createdAt", r.getCreatedAt().toString());
                    return m;
                }).toList();
        return ResponseEntity.ok(ApiResponse.ok("Đánh giá của bạn", items));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> create(
            @AuthenticationPrincipal UserEntity user,
            @RequestBody CreateReviewRequest req) {
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Chưa đăng nhập");
        }
        int rating = Math.max(1, Math.min(5, req != null ? req.rating : 5));
        ReviewEntity entity = new ReviewEntity();
        entity.setUser(user);
        entity.setRating(rating);
        entity.setComment(req != null && req.comment != null ? req.comment.trim() : "");
        entity = reviewRepository.save(entity);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", entity.getId());
        m.put("rating", entity.getRating());
        m.put("comment", entity.getComment());
        m.put("createdAt", entity.getCreatedAt().toString());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Cảm ơn bạn đã gửi đánh giá!", m));
    }
}
