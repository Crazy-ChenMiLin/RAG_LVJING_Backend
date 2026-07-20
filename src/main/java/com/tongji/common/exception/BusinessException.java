package com.tongji.common.exception;

import lombok.Getter;

/**
 * 业务异常，统一通过 GlobalExceptionHandler 捕获并返回 ApiResponse。
 */
@Getter
public class BusinessException extends RuntimeException {
    private final int code;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getDefaultMessage());
        this.code = errorCode.getCode();
    }

    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.code = errorCode.getCode();
    }
}
