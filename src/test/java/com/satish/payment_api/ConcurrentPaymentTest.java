package com.satish.payment_api;

import com.satish.payment_api.dto.PaymentRequest;
import com.satish.payment_api.model.Account;
import com.satish.payment_api.repository.AccountRepository;
import com.satish.payment_api.repository.PaymentRepository;
import com.satish.payment_api.service.PaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import java.math.BigDecimal;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
class ConcurrentPaymentTest {

    @Autowired
    private PaymentService service;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @BeforeEach
    void resetData() {
        paymentRepository.deleteAll();
        resetAccount("A1", "1000.00");
        resetAccount("B1", "500.00");
    }

    private void resetAccount(String id, String balance) {
        Account account = accountRepository.findById(id).orElseThrow();
        account.setBalance(new BigDecimal(balance));
        accountRepository.save(account);
    }

    @Test
    void twoSimultaneousPayments_onlyOneCanSucceed() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();

        for (int i = 0; i < 2; i++) {
            String key = "concurrent-key-" + i;
            pool.submit(() -> {
                ready.countDown();
                go.await();
                try {
                    service.initiate(new PaymentRequest("A1", "B1", new BigDecimal("600")), key);
                    succeeded.incrementAndGet();
                } catch (Exception e) {
                    failed.incrementAndGet();
                }
                return null;
            });
        }

        ready.await();
        go.countDown();
        pool.shutdown();
        pool.awaitTermination(15, TimeUnit.SECONDS);

        assertEquals(1, succeeded.get());
        assertEquals(1, failed.get());

        Account sender = accountRepository.findById("A1").orElseThrow();
        assertEquals(0, new BigDecimal("400.00").compareTo(sender.getBalance()));
    }
}