package com.hc.crm.common;

/** 可预期的业务异常，由全局处理器转换为客户端错误。 */
public class BizException extends RuntimeException {
    private final int code;
    public BizException(String message) { this(400, message); }
    public BizException(int code, String message) { super(message); this.code = code; }
    public int getCode() { return code; }
}
