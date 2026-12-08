package com.satish.payment_api.service;

import com.satish.payment_api.dto.PaymentRequest;
import com.satish.payment_api.exception.AccountNotFoundException;
import com.satish.payment_api.exception.InsufficientFundsException;
import com.satish.payment_api.exception.InvalidPaymentException;
import com.satish.payment_api.exception.PaymentNotFoundException;
import com.satish.payment_api.exception.PaymentStateException;
import com.satish.payment_api.model.Account;
import com.satish.payment_api.model.Payment;
import com.satish.payment_api.model.PaymentStatus;
import com.satish.payment_api.repository.AccountRepository;
import com.satish.payment_api.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
public class PaymentService {

    private final PaymentRepository repository;
    private final AccountRepository accountRepository;

    public PaymentService(PaymentRepository repository, AccountRepository accountRepository) {
        this.repository = repository;
        this.accountRepository = accountRepository;
    }

    public Optional<Payment> findByIdempotencyKey(String key) {
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }
        return repository.findByIdempotencyKey(key);
    }

    @Transactional
    public Payment initiate(PaymentRequest request, String idempotencyKey) {
        if (request.senderId().equals(request.receiverId())) {
            throw new InvalidPaymentException("Sender and receiver cannot be the same");
        }

        Account sender = findAccount(request.senderId());
        Account receiver = findAccount(request.receiverId());

        if (sender.getBalance().compareTo(request.amount()) < 0) {
            throw new InsufficientFundsException("Insufficient funds in account " + sender.getId());
        }

        sender.setBalance(sender.getBalance().subtract(request.amount()));
        receiver.setBalance(receiver.getBalance().add(request.amount()));
        accountRepository.save(sender);
        accountRepository.save(receiver);

        Payment payment = new Payment();
        payment.setSenderId(request.senderId());
        payment.setReceiverId(request.receiverId());
        payment.setAmount(request.amount());
        payment.setStatus(PaymentStatus.COMPLETED);
        payment.setCreatedAt(LocalDateTime.now());
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            payment.setIdempotencyKey(idempotencyKey);
        }
        return repository.save(payment);
    }

    public Payment getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new PaymentNotFoundException(id));
    }

    @Transactional
    public Payment refund(Long id) {
        Payment payment = getById(id);

        if (payment.getStatus() != PaymentStatus.COMPLETED) {
            throw new PaymentStateException(
                    "Only COMPLETED payments can be refunded. Current status: " + payment.getStatus());
        }

        Account sender = findAccount(payment.getSenderId());
        Account receiver = findAccount(payment.getReceiverId());

        if (receiver.getBalance().compareTo(payment.getAmount()) < 0) {
            throw new InsufficientFundsException(
                    "Receiver " + receiver.getId() + " has insufficient funds for the refund");
        }

        receiver.setBalance(receiver.getBalance().subtract(payment.getAmount()));
        sender.setBalance(sender.getBalance().add(payment.getAmount()));
        accountRepository.save(sender);
        accountRepository.save(receiver);

        payment.setStatus(PaymentStatus.REFUNDED);
        return repository.save(payment);
    }

    private Account findAccount(String id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> new AccountNotFoundException(id));
    }
}