package com.paymentgateway.ledger.controller;

import com.paymentgateway.ledger.controller.dto.BalanceResponse;
import com.paymentgateway.ledger.entity.Account;
import com.paymentgateway.ledger.service.AccountService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/internal")
@RequiredArgsConstructor
public class InternalLedgerController {

    private final AccountService accountService;

    @GetMapping("/accounts/{accountId}/balance")
    public ResponseEntity<BalanceResponse> getBalance(@PathVariable String accountId) {
        Account account = accountService.getById(accountId);
        BalanceResponse response = BalanceResponse.builder()
                .accountId(account.getId())
                .balance(account.getBalance())
                .currency(account.getCurrency())
                .build();
        return ResponseEntity.ok(response);
    }
}
