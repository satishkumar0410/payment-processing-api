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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private AccountRepository accountRepository;

    @InjectMocks
    private PaymentService service;

    private BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    @Test
    void initiate_movesMoneyAndMarksCompleted() {
        Account sender = new Account("A1", money("1000"));
        Account receiver = new Account("B1", money("500"));
        when(accountRepository.findById("A1")).thenReturn(Optional.of(sender));
        when(accountRepository.findById("B1")).thenReturn(Optional.of(receiver));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        Payment result = service.initiate(new PaymentRequest("A1", "B1", money("300")), null);

        assertEquals(PaymentStatus.COMPLETED, result.getStatus());
        assertEquals(0, money("700").compareTo(sender.getBalance()));
        assertEquals(0, money("800").compareTo(receiver.getBalance()));
    }

    @Test
    void initiate_sameSenderAndReceiver_isRejected() {
        assertThrows(InvalidPaymentException.class,
                () -> service.initiate(new PaymentRequest("A1", "A1", money("10")), null));
    }

    @Test
    void initiate_insufficientFunds_isRejectedAndNothingSaved() {
        when(accountRepository.findById("A1")).thenReturn(Optional.of(new Account("A1", money("100"))));
        when(accountRepository.findById("B1")).thenReturn(Optional.of(new Account("B1", money("500"))));

        assertThrows(InsufficientFundsException.class,
                () -> service.initiate(new PaymentRequest("A1", "B1", money("500")), null));

        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void initiate_unknownSender_throwsAccountNotFound() {
        when(accountRepository.findById("ZZ")).thenReturn(Optional.empty());

        assertThrows(AccountNotFoundException.class,
                () -> service.initiate(new PaymentRequest("ZZ", "B1", money("10")), null));
    }

    @Test
    void getById_missingPayment_throwsNotFound() {
        when(paymentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(PaymentNotFoundException.class, () -> service.getById(99L));
    }

    @Test
    void refund_completedPayment_restoresBalances() {
        Payment payment = new Payment();
        payment.setSenderId("A1");
        payment.setReceiverId("B1");
        payment.setAmount(money("300"));
        payment.setStatus(PaymentStatus.COMPLETED);

        Account sender = new Account("A1", money("700"));
        Account receiver = new Account("B1", money("800"));

        when(paymentRepository.findById(1L)).thenReturn(Optional.of(payment));
        when(accountRepository.findById("A1")).thenReturn(Optional.of(sender));
        when(accountRepository.findById("B1")).thenReturn(Optional.of(receiver));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        Payment result = service.refund(1L);

        assertEquals(PaymentStatus.REFUNDED, result.getStatus());
        assertEquals(0, money("1000").compareTo(sender.getBalance()));
        assertEquals(0, money("500").compareTo(receiver.getBalance()));
    }

    @Test
    void refund_alreadyRefunded_throwsStateException() {
        Payment payment = new Payment();
        payment.setStatus(PaymentStatus.REFUNDED);
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(payment));

        assertThrows(PaymentStateException.class, () -> service.refund(1L));
    }

    @Test
    void refund_receiverHasTooLittleMoney_isRejected() {
        Payment payment = new Payment();
        payment.setSenderId("A1");
        payment.setReceiverId("B1");
        payment.setAmount(money("300"));
        payment.setStatus(PaymentStatus.COMPLETED);

        when(paymentRepository.findById(1L)).thenReturn(Optional.of(payment));
        when(accountRepository.findById("A1")).thenReturn(Optional.of(new Account("A1", money("700"))));
        when(accountRepository.findById("B1")).thenReturn(Optional.of(new Account("B1", money("100"))));

        assertThrows(InsufficientFundsException.class, () -> service.refund(1L));
    }
}