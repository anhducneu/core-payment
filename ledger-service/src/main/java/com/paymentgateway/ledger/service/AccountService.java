package com.paymentgateway.ledger.service;

import com.paymentgateway.ledger.entity.Account;
import com.paymentgateway.ledger.entity.enums.AccountType;
import com.paymentgateway.ledger.repository.AccountRepository;
import com.paymentgateway.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccountService {

    private final AccountRepository accountRepository;

    @Transactional
    public Account getOrCreate(String accountId, AccountType type, UUID ownerId) {
        return accountRepository.findById(accountId).orElseGet(() -> {
            log.info("Creating new account: id={}, type={}", accountId, type);
            Account account = Account.builder()
                    .id(accountId)
                    .accountType(type)
                    .ownerId(ownerId)
                    .balance(BigDecimal.ZERO)
                    .currency("VND")
                    .build();
            return accountRepository.save(account);
        });
    }

    @Transactional
    public Account getForUpdate(String accountId) {
        return accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account", accountId));
    }

    @Transactional(readOnly = true)
    public Account getById(String accountId) {
        return accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account", accountId));
    }
}
