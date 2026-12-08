package com.mywallet.network;

import java.util.List;
import java.util.Map;

public class ApiModels {

    public static class ApiResponse<T> {
        public boolean success;
        public String message;
        public String errorCode;
        public T data;
        public Map<String, String> errors;
        public String timestamp;
    }

    public static class RegisterRequest {
        public String username;
        public String email;
        public String password;
        public String fullName;

        public RegisterRequest(String username, String email, String password, String fullName) {
            this.username = username;
            this.email = email;
            this.password = password;
            this.fullName = fullName;
        }
    }

    public static class LoginRequest {
        public String identifier;
        public String password;

        public LoginRequest(String identifier, String password) {
            this.identifier = identifier;
            this.password = password;
        }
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

        public AvatarUpdateRequest(String avatarUrl) {
            this.avatarUrl = avatarUrl;
        }
    }

    public static class UserDto {
        public long id;
        public String username;
        public String email;
        public String fullName;
        public String avatarUrl;
        public String defaultCurrency;
        public String appLanguage;
        public String voiceLanguage;
        public boolean onboardingCompleted;
        public String role;
    }

    public static class AuthPayload {
        public String accessToken;
        public String refreshToken;
        public long expiresIn;
        public UserDto user;
    }

    public static class TxSyncDto {
        public String id;
        public Long serverId;
        public String title;
        public String category;
        public String wallet;
        public String time;
        public String date;
        public long amount;
        public boolean hasReceiptPhoto;
        public double latitude;
        public double longitude;
        public String locationName;
        public String photoUri;
        public String note;
    }

    public static class BatchSyncRequest {
        public List<TxSyncDto> transactions;

        public BatchSyncRequest(List<TxSyncDto> transactions) {
            this.transactions = transactions;
        }
    }

    public static class WalletDto {
        public long id;
        public String name;
        public String walletType;
        public long balance;
        public String currencyCode;
    }

    public static class CreateWalletRequest {
        public String name;
        public String walletType;
        public long initialBalance;
        public String currencyCode;

        public CreateWalletRequest(String name, String walletType, long initialBalance, String currencyCode) {
            this.name = name;
            this.walletType = walletType;
            this.initialBalance = initialBalance;
            this.currencyCode = currencyCode;
        }
    }

    public static class TransferRequest {
        public String fromWallet;
        public String toWallet;
        public long amount;
        public String note;

        public TransferRequest(String fromWallet, String toWallet, long amount, String note) {
            this.fromWallet = fromWallet;
            this.toWallet = toWallet;
            this.amount = amount;
            this.note = note;
        }
    }

    public static class BudgetDto {
        public long id;
        public String categoryName;
        public String colorHex;
        public long limitAmount;
        public String periodType;
        public String startDate;
        public String endDate;
    }

    public static class UpsertBudgetRequest {
        public String categoryName;
        public long limitAmount;
        public String periodType;

        public UpsertBudgetRequest(String categoryName, long limitAmount, String periodType) {
            this.categoryName = categoryName;
            this.limitAmount = limitAmount;
            this.periodType = periodType;
        }
    }

    public static class PasswordChangeRequest {
        public String currentPassword;
        public String newPassword;

        public PasswordChangeRequest(String currentPassword, String newPassword) {
            this.currentPassword = currentPassword;
            this.newPassword = newPassword;
        }
    }

    public static class NotificationDto {
        public long id;
        public String title;
        public String content;
        public boolean read;
        public String createdAt;
    }

    public static class ReviewDto {
        public long id;
        public int rating;
        public String comment;
        public String adminReply;
        public String createdAt;
    }

    public static class CreateReviewRequest {
        public int rating;
        public String comment;

        public CreateReviewRequest(int rating, String comment) {
            this.rating = rating;
            this.comment = comment;
        }
    }

    // ==================== ADMIN CLIENT-TO-SERVER ====================

    public static class AdminOverviewDto {
        public String serverName;
        public int serverPort;
        public String database;
        public long uptimeSeconds;
        public long memoryUsedMb;
        public long memoryMaxMb;
        public long totalRequests;
        public int totalUsers;
        public long activeUsers;
        public long adminUsers;
        public long totalTransactions;
        public long totalWallets;
        public long totalCategories;
        public long onlineClients;
        public int trackedClients;
    }

    public static class ClientConnectionDto {
        public String connectionId;
        public Long userId;
        public String username;
        public String avatarUrl;
        public String role;
        public String clientIp;
        public String clientType;
        public String userAgent;
        public String lastEndpoint;
        public int lastStatus;
        public long lastLatencyMs;
        public long requestCount;
        public String connectedAt;
        public String lastSeenAt;
        public String state;
        public long idleSeconds;
    }

    public static class AdminUserDto {
        public long id;
        public String username;
        public String email;
        public String fullName;
        public String avatarUrl;
        public String role;
        public String status;
        public int walletCount;
        public long totalBalance;
        public int txCount;
        public String createdAt;
    }

    public static class AdminCreateUserRequest {
        public String username;
        public String email;
        public String password;
        public String fullName;
        public String role;

        public AdminCreateUserRequest(String username, String email, String password, String fullName, String role) {
            this.username = username;
            this.email = email;
            this.password = password;
            this.fullName = fullName;
            this.role = role;
        }
    }

    public static class AdminStatusRequest {
        public String status;
        public AdminStatusRequest(String status) { this.status = status; }
    }

    public static class AdminRoleRequest {
        public String role;
        public AdminRoleRequest(String role) { this.role = role; }
    }

    public static class AdminNotifyRequest {
        public String title;
        public String content;
        public AdminNotifyRequest(String title, String content) {
            this.title = title;
            this.content = content;
        }
    }

    public static class AdminCategoryDto {
        public long id;
        public String name;
        public String type;
        public String iconKey;
        public String colorHex;
        public boolean isSystem;
        public String ownerUsername;
    }

    public static class AdminCategoryUpsertRequest {
        public String name;
        public String type;
        public String iconKey;
        public String colorHex;
        public Boolean isSystem;

        public AdminCategoryUpsertRequest(String name, String type, String iconKey, String colorHex, boolean isSystem) {
            this.name = name;
            this.type = type;
            this.iconKey = iconKey;
            this.colorHex = colorHex;
            this.isSystem = isSystem;
        }
    }

    public static class ServerLogEntryDto {
        public long seq;
        public String timestamp;
        public String level;
        public String source;
        public String message;
        public String kind;
        public String method;
        public String path;
        public Integer httpStatus;
        public Long latencyMs;
        public String username;
        public String avatarUrl;
        public String clientIp;
        public String clientType;
        public String clientGroup;
        public String logCategory;
        public String actionLabel;
    }
}
