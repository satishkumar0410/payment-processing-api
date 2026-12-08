package com.satish.payment_api.exception;

public class PaymentStateException extends RuntimeException {
    public PaymentStateException(String message) {
        super(message);
    }
}