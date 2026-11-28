package com.hc.crm.controller;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.hc.crm.common.ApiResponse;
import com.hc.crm.domain.*;
import com.hc.crm.repository.*;
import com.hc.crm.security.RequirePermission;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;
/** Webhook 订阅和投递日志管理。 */
@RestController @RequestMapping("/api/webhooks") @RequiredArgsConstructor
public class WebhookController {
    private final WebhookSubscriptionMapper subscriptionMapper;private final WebhookLogMapper logMapper;
    @GetMapping @RequirePermission("system:manage") public ApiResponse<List<WebhookSubscription>> list(){return ApiResponse.ok(subscriptionMapper.selectList(null));}
    @PostMapping @RequirePermission("system:manage") public ApiResponse<WebhookSubscription> save(@RequestBody WebhookSubscription value){if(value.getId()==null)subscriptionMapper.insert(value);else subscriptionMapper.updateById(value);return ApiResponse.ok(value);}
    @DeleteMapping("/{id}") @RequirePermission("system:manage") public ApiResponse<Void> delete(@PathVariable Long id){subscriptionMapper.deleteById(id);return ApiResponse.ok();}
    @GetMapping("/logs") @RequirePermission("system:manage") public ApiResponse<List<WebhookLog>> logs(@RequestParam(required=false)Long subscriptionId){return ApiResponse.ok(logMapper.selectList(Wrappers.<WebhookLog>lambdaQuery().eq(subscriptionId!=null,WebhookLog::getSubscriptionId,subscriptionId).orderByDesc(WebhookLog::getId).last("LIMIT 200")));}
}
