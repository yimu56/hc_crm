package com.hc.crm.config;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import java.util.*;

/** 安全密钥、MCP 暴露范围和附件目录配置。 */
@Component
@ConfigurationProperties(prefix = "crm")
public class CrmProperties {
    private final Jwt jwt = new Jwt();
    private final Mcp mcp = new Mcp();
    private String uploadDir = "./uploads";
    private int webhookTimeoutMs = 5000;
    @PostConstruct
    void validateSecrets() {
        if (jwt.secret == null || jwt.secret.length() < 32 || jwt.secret.startsWith("REPLACE_")) throw new IllegalStateException("CRM_JWT_SECRET 必须设置为至少 32 字节的随机密钥");
        if (mcp.token == null || mcp.token.length() < 24 || mcp.token.startsWith("REPLACE_")) throw new IllegalStateException("CRM_MCP_TOKEN 必须设置为至少 24 字节的随机令牌");
    }
    public Jwt getJwt() { return jwt; }
    public Mcp getMcp() { return mcp; }
    public String getUploadDir() { return uploadDir; }
    public void setUploadDir(String value) { uploadDir = value; }
    public int getWebhookTimeoutMs() { return webhookTimeoutMs; }
    public void setWebhookTimeoutMs(int value) { webhookTimeoutMs = value; }
    public static class Jwt {
        private String secret;
        private long expireHours = 12;
        public String getSecret() { return secret; }
        public void setSecret(String value) { secret = value; }
        public long getExpireHours() { return expireHours; }
        public void setExpireHours(long value) { expireHours = value; }
    }
    public static class Mcp {
        private String token;
        private Set<String> enabledTools = new LinkedHashSet<>();
        public String getToken() { return token; }
        public void setToken(String value) { token = value; }
        public Set<String> getEnabledTools() { return enabledTools; }
        public void setEnabledTools(Set<String> value) { enabledTools = value; }
    }
}
