package com.hc.crm.controller;

import com.hc.crm.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import javax.sql.DataSource;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.*;

/** 不暴露连接细节的数据库与 Redis 健康检查。 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class HealthController {
    private final DataSource dataSource;
    private final RedisConnectionFactory redisFactory;
    @GetMapping("/health") public ResponseEntity<ApiResponse<Map<String, Object>>> health() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("time", LocalDateTime.now());
        try (Connection connection = dataSource.getConnection()) { result.put("database", connection.isValid(2) ? "UP" : "DOWN"); }
        catch (Exception e) { result.put("database", "DOWN"); }
        try (var connection = redisFactory.getConnection()) { result.put("redis", "PONG".equals(connection.ping()) ? "UP" : "DOWN"); }
        catch (Exception e) { result.put("redis", "DOWN"); }
        boolean up = "UP".equals(result.get("database")) && "UP".equals(result.get("redis"));
        result.put("status", up ? "UP" : "DEGRADED");
        return ResponseEntity.status(up ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE).body(ApiResponse.ok(result));
    }
}
