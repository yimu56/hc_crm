package com.hc.crm.controller;
import com.hc.crm.common.ApiResponse;
import com.hc.crm.domain.*;
import com.hc.crm.security.RequirePermission;
import com.hc.crm.service.ApprovalService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.*;
/** 审批流配置与处理 REST API。 */
@RestController @RequestMapping("/api/approvals") @RequiredArgsConstructor
public class ApprovalController {
    private final ApprovalService approvalService;
    public record SubmitRequest(String bizType,Long bizId){}
    public record ApproveRequest(boolean approved,String comment){}
    @PostMapping("/submit") @RequirePermission("contract:edit") public ApiResponse<ApprovalInstance> submit(@RequestBody SubmitRequest request){return ApiResponse.ok(approvalService.submit(request.bizType(),request.bizId()));}
    @PostMapping("/{id}/action") @RequirePermission("contract:approve") public ApiResponse<ApprovalInstance> approve(@PathVariable Long id,@RequestBody ApproveRequest request){return ApiResponse.ok(approvalService.approve(id,request.approved(),request.comment()));}
    @GetMapping("/pending") @RequirePermission("contract:approve") public ApiResponse<List<ApprovalInstance>> pending(){return ApiResponse.ok(approvalService.myTasks());}
    @GetMapping("/{id}") @RequirePermission("contract:view") public ApiResponse<Map<String,Object>> detail(@PathVariable Long id){return ApiResponse.ok(approvalService.detail(id));}
    @GetMapping("/flows") @RequirePermission("contract:view") public ApiResponse<List<ApprovalFlow>> flows(){return ApiResponse.ok(approvalService.flows());}
    @PostMapping("/flows") @RequirePermission("system:manage") public ApiResponse<ApprovalFlow> flow(@RequestBody ApprovalFlow value){return ApiResponse.ok(approvalService.saveFlow(value));}
    @GetMapping("/flows/{id}/nodes") @RequirePermission("contract:view") public ApiResponse<List<ApprovalNode>> nodes(@PathVariable Long id){return ApiResponse.ok(approvalService.nodes(id));}
    @PostMapping("/nodes") @RequirePermission("system:manage") public ApiResponse<ApprovalNode> node(@RequestBody ApprovalNode value){return ApiResponse.ok(approvalService.saveNode(value));}
}
