package com.hc.crm.common;

/** 统一 REST 响应结构。 */
public record ApiResponse<T>(int code, String message, T data, long timestamp) {
    public static <T> ApiResponse<T> ok(T data) { return new ApiResponse<>(0, "成功", data, System.currentTimeMillis()); }
    public static ApiResponse<Void> ok() { return ok(null); }
    public static <T> ApiResponse<T> fail(int code, String message) { return new ApiResponse<>(code, message, null, System.currentTimeMillis()); }
}
