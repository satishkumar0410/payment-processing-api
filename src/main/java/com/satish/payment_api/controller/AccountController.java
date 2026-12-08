package com.satish.payment_api.controller;

import com.satish.payment_api.exception.AccountNotFoundException;
import com.satish.payment_api.model.Account;
import com.satish.payment_api.repository.AccountRepository;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountRepository accountRepository;

    public AccountController(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @GetMapping("/{id}")
    public Account getById(@PathVariable String id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> new AccountNotFoundException(id));
    }
}