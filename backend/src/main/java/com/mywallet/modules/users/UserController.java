package com.mywallet.modules.users;

import com.mywallet.admin.service.ServerMonitorService;
import com.mywallet.common.ApiException;
import com.mywallet.common.ApiResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ServerMonitorService monitorService;

    @Value("${app.storage.upload-dir:uploads}")
    private String uploadDir;

    public UserController(UserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          ServerMonitorService monitorService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.monitorService = monitorService;
    }

    public static class PasswordChangeRequest {
        public String currentPassword;
        public String newPassword;
    }

    public static class OnboardingRequest {
        public String fullName;
        public String avatarUrl;
        public String defaultCurrency;
        public String appLanguage;
        public String voiceLanguage;
        public Boolean onboardingCompleted;
    }

    public static class AvatarUpdateRequest {
        public String avatarUrl;
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<Map<String, Object>>> me(@AuthenticationPrincipal UserEntity user) {
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Chưa đăng nhập");
        }
        return ResponseEntity.ok(ApiResponse.ok("Lấy hồ sơ thành công", toDto(user)));
    }

    @PutMapping("/me/onboarding")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateOnboarding(
            @AuthenticationPrincipal UserEntity principal,
            @RequestBody OnboardingRequest req) {
        if (principal == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Chưa đăng nhập");
        }
        UserEntity user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Không tìm thấy người dùng"));

        if (req.fullName != null && !req.fullName.isBlank()) {
            user.setFullName(req.fullName.trim());
        }
        if (req.avatarUrl != null && !req.avatarUrl.isBlank()) {
            user.setAvatarUrl(req.avatarUrl);
        }
        if (req.defaultCurrency != null && !req.defaultCurrency.isBlank()) {
            user.setDefaultCurrency(req.defaultCurrency.trim().toUpperCase());
        }
        if (req.appLanguage != null && !req.appLanguage.isBlank()) {
            user.setAppLanguage(req.appLanguage.trim());
        }
        if (req.voiceLanguage != null && !req.voiceLanguage.isBlank()) {
            user.setVoiceLanguage(req.voiceLanguage.trim());
        }
        if (req.onboardingCompleted != null) {
            user.setOnboardingCompleted(req.onboardingCompleted);
        } else {
            user.setOnboardingCompleted(true);
        }

        user = userRepository.save(user);
        if (user.getAvatarUrl() != null && !user.getAvatarUrl().isBlank()) {
            persistDataUrlBackup(user.getId(), user.getAvatarUrl());
            monitorService.registerUserAvatar(user.getUsername(), user.getAvatarUrl());
        }
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật hồ sơ thành công", toDto(user)));
    }

    @PostMapping(value = "/me/avatar", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> uploadAvatarBase64(
            @AuthenticationPrincipal UserEntity principal,
            @RequestBody AvatarUpdateRequest req) {
        if (principal == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Chưa đăng nhập");
        }
        if (req == null || req.avatarUrl == null || req.avatarUrl.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_AVATAR", "Dữ liệu ảnh đại diện không hợp lệ");
        }
        UserEntity user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Không tìm thấy người dùng"));
        user.setAvatarUrl(req.avatarUrl.trim());
        user = userRepository.save(user);
        persistDataUrlBackup(user.getId(), user.getAvatarUrl());
        monitorService.registerUserAvatar(user.getUsername(), user.getAvatarUrl());
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật ảnh đại diện thành công", toDto(user)));
    }

    @PostMapping(value = "/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> uploadAvatarMultipart(
            @AuthenticationPrincipal UserEntity principal,
            @RequestParam("file") MultipartFile file) {
        if (principal == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Chưa đăng nhập");
        }
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_FILE", "Vui lòng chọn tệp ảnh");
        }
        try {
            UserEntity user = userRepository.findById(principal.getId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Không tìm thấy người dùng"));
            byte[] bytes = file.getBytes();
            Path avatarsDir = Paths.get(uploadDir, "avatars").toAbsolutePath().normalize();
            Files.createDirectories(avatarsDir);
            String ext = ".jpg";
            String contentType = file.getContentType();
            String mime = "image/jpeg";
            if (contentType != null && contentType.contains("png")) {
                ext = ".png";
                mime = "image/png";
            }
            String filename = "user_" + user.getId() + "_" + System.currentTimeMillis() + ext;
            Files.write(avatarsDir.resolve(filename), bytes);

            String dataUri = "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(bytes);
            user.setAvatarUrl(dataUri);
            user = userRepository.save(user);
            monitorService.registerUserAvatar(user.getUsername(), dataUri);
            return ResponseEntity.ok(ApiResponse.ok("Cập nhật ảnh đại diện thành công", toDto(user)));
        } catch (ApiException ae) {
            throw ae;
        } catch (Exception e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "UPLOAD_FAILED", "Không thể lưu ảnh đại diện");
        }
    }

    private void persistDataUrlBackup(Long userId, String avatarUrl) {
        if (avatarUrl == null || !avatarUrl.startsWith("data:image/")) return;
        try {
            int comma = avatarUrl.indexOf(',');
            if (comma <= 0) return;
            String header = avatarUrl.substring(0, comma);
            String base64 = avatarUrl.substring(comma + 1);
            byte[] bytes = Base64.getDecoder().decode(base64);
            Path avatarsDir = Paths.get(uploadDir, "avatars").toAbsolutePath().normalize();
            Files.createDirectories(avatarsDir);
            String ext = header.contains("png") ? ".png" : ".jpg";
            Files.write(avatarsDir.resolve("user_" + userId + ext), bytes);
        } catch (Exception ignored) {
        }
    }

    @PutMapping("/me/password")
    @Transactional
    public ResponseEntity<ApiResponse<Object>> changePassword(
            @AuthenticationPrincipal UserEntity principal,
            @RequestBody PasswordChangeRequest req) {
        if (principal == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Chưa đăng nhập");
        }
        UserEntity user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Không tìm thấy người dùng"));

        if (req == null || req.currentPassword == null || req.newPassword == null || req.newPassword.length() < 6) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PASSWORD", "Mật khẩu mới cần tối thiểu 6 ký tự");
        }
        if (!passwordEncoder.matches(req.currentPassword, user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "WRONG_PASSWORD", "Mật khẩu hiện tại không đúng");
        }
        user.setPasswordHash(passwordEncoder.encode(req.newPassword));
        userRepository.save(user);
        return ResponseEntity.ok(ApiResponse.ok("Đổi mật khẩu thành công", null));
    }

    private Map<String, Object> toDto(UserEntity user) {
        Map<String, Object> dto = new LinkedHashMap<>();
        dto.put("id", user.getId());
        dto.put("username", user.getUsername());
        dto.put("email", user.getEmail());
        dto.put("fullName", user.getFullName());
        dto.put("avatarUrl", user.getAvatarUrl());
        dto.put("defaultCurrency", user.getDefaultCurrency());
        dto.put("appLanguage", user.getAppLanguage());
        dto.put("voiceLanguage", user.getVoiceLanguage());
        dto.put("onboardingCompleted", user.isOnboardingCompleted());
        dto.put("role", user.getRole());
        dto.put("status", user.getStatus());
        return dto;
    }
}
