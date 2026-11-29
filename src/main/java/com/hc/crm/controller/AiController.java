package com.hc.crm.controller;
import com.hc.crm.common.ApiResponse;
import com.hc.crm.service.AiService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
/** AI Skills HTTP 接口。 */
@RestController @RequestMapping("/api/skills") @RequiredArgsConstructor
public class AiController {
    private final AiService aiService;
    public record TextRequest(String text){}
    public record DuplicateRequest(String companyName,String phone){}
    public record FollowTextRequest(String text){}
    @PostMapping("/natural-lead") public ApiResponse<Map<String,Object>> naturalLead(@RequestBody TextRequest request,@RequestHeader("Authorization")String authorization){return ApiResponse.ok(aiService.createLeadFromText(request.text(),authorization));}
    @PostMapping("/natural-follow") public ApiResponse<Map<String,Object>> naturalFollow(@RequestBody FollowTextRequest request,@RequestHeader("Authorization")String authorization){return ApiResponse.ok(aiService.createFollowFromText(request.text(),authorization));}
    @PostMapping("/duplicate-check") public ApiResponse<Map<String,Object>> duplicate(@RequestBody DuplicateRequest request,@RequestHeader("Authorization")String authorization){return ApiResponse.ok(aiService.smartDuplicate(request.companyName(),request.phone(),authorization));}
    @GetMapping("/follow-summary") public ApiResponse<Map<String,Object>> followSummary(@RequestParam String bizType,@RequestParam Long bizId,@RequestHeader("Authorization")String authorization){return ApiResponse.ok(aiService.followSummary(bizType,bizId,authorization));}
    @GetMapping("/customer-summary/{id}") public ApiResponse<Map<String,Object>> customerSummary(@PathVariable Long id,@RequestHeader("Authorization")String authorization){return ApiResponse.ok(aiService.customerSummary(id,authorization));}
}
