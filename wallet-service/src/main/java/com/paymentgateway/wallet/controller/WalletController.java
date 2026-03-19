package com.paymentgateway.wallet.controller;

import com.paymentgateway.common.dto.ApiResponse;
import com.paymentgateway.wallet.dto.*;
import com.paymentgateway.wallet.entity.WalletTransaction;
import com.paymentgateway.wallet.service.WalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/wallet")
@RequiredArgsConstructor
@Slf4j
public class WalletController {

    private final WalletService walletService;

    @GetMapping("/balance")
    public ResponseEntity<ApiResponse<WalletBalanceResponse>> getBalance(
            @RequestHeader("X-User-Id") UUID userId) {
        WalletBalanceResponse balance = walletService.getBalance(userId);
        return ResponseEntity.ok(ApiResponse.success(balance));
    }

    @PostMapping("/topup")
    public ResponseEntity<ApiResponse<String>> topUp(
            @RequestHeader("X-User-Id") UUID userId,
            @Valid @RequestBody TopupRequest request) {
        WalletTransaction txn = walletService.topUp(userId, request.getAmount(), request.getSource());
        return ResponseEntity.ok(ApiResponse.success("Top-up successful. Transaction ID: " + txn.getId()));
    }

    @PostMapping("/pay")
    public ResponseEntity<ApiResponse<String>> pay(
            @RequestHeader("X-User-Id") UUID userId,
            @Valid @RequestBody PayRequest request) {
        WalletTransaction txn = walletService.pay(userId, request.getMerchantId(), request.getAmount(), request.getOrderId());
        return ResponseEntity.ok(ApiResponse.success("Payment successful. Transaction ID: " + txn.getId()));
    }

    @PostMapping("/transfer")
    public ResponseEntity<ApiResponse<String>> transfer(
            @RequestHeader("X-User-Id") UUID userId,
            @Valid @RequestBody TransferRequest request) {
        WalletTransaction txn = walletService.transfer(userId, request.getToUserId(), request.getAmount());
        return ResponseEntity.ok(ApiResponse.success("Transfer successful. Transaction ID: " + txn.getId()));
    }

    @PostMapping("/withdraw")
    public ResponseEntity<ApiResponse<String>> withdraw(
            @RequestHeader("X-User-Id") UUID userId,
            @Valid @RequestBody WithdrawRequest request) {
        WalletTransaction txn = walletService.withdraw(userId, request.getAmount(), request.getBankAccount());
        return ResponseEntity.ok(ApiResponse.success("Withdrawal successful. Transaction ID: " + txn.getId()));
    }

    @GetMapping("/transactions")
    public ResponseEntity<ApiResponse<List<WalletTransactionResponse>>> getTransactions(
            @RequestHeader("X-User-Id") UUID userId) {
        List<WalletTransactionResponse> transactions = walletService.getTransactions(userId);
        return ResponseEntity.ok(ApiResponse.success(transactions));
    }
}
