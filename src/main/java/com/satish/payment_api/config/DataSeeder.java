package com.satish.payment_api.config;

import com.satish.payment_api.model.Account;
import com.satish.payment_api.repository.AccountRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;

@Component
public class DataSeeder implements CommandLineRunner {

    private final AccountRepository accountRepository;

    public DataSeeder(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Override
    public void run(String... args) {
        accountRepository.save(new Account("A1", new BigDecimal("1000.00")));
        accountRepository.save(new Account("B1", new BigDecimal("500.00")));
        accountRepository.save(new Account("C1", new BigDecimal("200.00")));
    }
}