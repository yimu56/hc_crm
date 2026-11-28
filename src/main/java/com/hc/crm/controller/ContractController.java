package com.hc.crm.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hc.crm.common.ApiResponse;
import com.hc.crm.domain.*;
import com.hc.crm.security.RequirePermission;
import com.hc.crm.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.List;

/** 合同、附件、报价及合同审批 REST API。 */
@RestController @RequestMapping("/api/contracts") @RequiredArgsConstructor
public class ContractController {
    private final ContractService contractService;private final ApprovalService approvalService;
    @GetMapping @RequirePermission("contract:view") public ApiResponse<IPage<Contract>> page(@RequestParam(defaultValue="1")long current,@RequestParam(defaultValue="20")long size,@RequestParam(required=false)String keyword,@RequestParam(required=false)String status,@RequestParam(required=false)Long customerId){return ApiResponse.ok(contractService.page(current,size,keyword,status,customerId));}
    @PostMapping @RequirePermission("contract:edit") public ApiResponse<Contract> create(@Valid @RequestBody Contract value){return ApiResponse.ok(contractService.create(value));}
    @GetMapping("/{id}") @RequirePermission("contract:view") public ApiResponse<Contract> get(@PathVariable Long id){return ApiResponse.ok(contractService.get(id));}
    @PutMapping("/{id}") @RequirePermission("contract:edit") public ApiResponse<Contract> update(@PathVariable Long id,@Valid @RequestBody Contract value){return ApiResponse.ok(contractService.update(id,value));}
    @DeleteMapping("/{id}") @RequirePermission("contract:edit") public ApiResponse<Void> delete(@PathVariable Long id){contractService.delete(id);return ApiResponse.ok();}
    @PostMapping("/{id}/attachments") @RequirePermission("contract:edit") public ApiResponse<String> attachment(@PathVariable Long id,@RequestParam("file")MultipartFile file)throws IOException{return ApiResponse.ok(contractService.saveAttachment(id,file.getOriginalFilename(),file.getBytes()));}
    @PostMapping("/{id}/approval") @RequirePermission("contract:edit") public ApiResponse<ApprovalInstance> submit(@PathVariable Long id){contractService.get(id);return ApiResponse.ok(approvalService.submit("CONTRACT",id));}
    @PostMapping("/quotes/{opportunityId}") @RequirePermission("contract:edit") public ApiResponse<Quote> quote(@PathVariable Long opportunityId){return ApiResponse.ok(contractService.generateQuote(opportunityId));}
    @GetMapping("/quotes/{opportunityId}") @RequirePermission("contract:view") public ApiResponse<List<Quote>> quotes(@PathVariable Long opportunityId){return ApiResponse.ok(contractService.quotes(opportunityId));}
    @GetMapping("/quote-items/{quoteId}") @RequirePermission("contract:view") public ApiResponse<List<QuoteItem>> quoteItems(@PathVariable Long quoteId){return ApiResponse.ok(contractService.quoteItems(quoteId));}
}
