package com.docuMind.backend.exception;

// a stock action the stock doesn't allow: taking out more than is on hand, a negative count (409)
public class StockException extends RuntimeException {
    public StockException(String message)
    {
        super(message);
    }
}
