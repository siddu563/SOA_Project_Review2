package com.learnknow.assignment.exception;

import com.learnknow.common.dto.ErrorResponse;
import com.learnknow.common.exception.BaseGlobalExceptionHandler;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler extends BaseGlobalExceptionHandler {

    @ExceptionHandler(EnrollmentRequiredException.class)
    public ResponseEntity<ErrorResponse> handleEnrollmentRequired(EnrollmentRequiredException ex, HttpServletRequest request) {
        return buildError(HttpStatus.FORBIDDEN, ex.getMessage(), request);
    }
}
