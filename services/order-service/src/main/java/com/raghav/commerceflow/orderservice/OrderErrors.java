package com.raghav.commerceflow.orderservice;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class OrderErrors {
    private static final Logger log = LoggerFactory.getLogger(OrderErrors.class);

    @ExceptionHandler(OrderNotFoundException.class)
    ProblemDetail notFound(OrderNotFoundException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(DuplicateSkuException.class)
    ProblemDetail duplicateSku(DuplicateSkuException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    /** 422: the JSON is valid, but its content cannot be processed (the SKUs do not exist). */
    @ExceptionHandler(UnknownProductsException.class)
    ProblemDetail unknownProducts(UnknownProductsException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, exception.getMessage());
        problem.setProperty("unknownSkus", exception.skus());
        return problem;
    }

    /** 503: a dependency failed, not the client; the request may succeed if retried later. */
    @ExceptionHandler(ProductServiceUnavailableException.class)
    ProblemDetail productServiceUnavailable(ProductServiceUnavailableException exception) {
        // Log the cause for operators; never return internal hosts or stack traces to clients.
        log.warn("Product lookup failed: {}", exception.getCause().toString());
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, exception.getMessage());
    }
}
