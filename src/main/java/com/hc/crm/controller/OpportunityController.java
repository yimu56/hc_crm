package com.hc.crm.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hc.crm.common.ApiResponse;
import com.hc.crm.domain.*;
import com.hc.crm.security.RequirePermission;
import com.hc.crm.service.OpportunityService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** 商机 REST API。 */
@RestController @RequestMapping("/api/opportunities") @RequiredArgsConstructor
public class OpportunityController {
    private final OpportunityService opportunityService;
    public record StageRequest(@NotBlank String stageCode,String remark){}
    @GetMapping @RequirePermission("opportunity:view") public ApiResponse<IPage<Opportunity>> page(@RequestParam(defaultValue="1")long current,@RequestParam(defaultValue="20")long size,@RequestParam(required=false)String keyword,@RequestParam(required=false)String stage,@RequestParam(required=false)Long customerId){return ApiResponse.ok(opportunityService.page(current,size,keyword,stage,customerId));}
    @PostMapping @RequirePermission("opportunity:edit") public ApiResponse<Opportunity> create(@Valid @RequestBody Opportunity value){return ApiResponse.ok(opportunityService.create(value));}
    @GetMapping("/{id}") @RequirePermission("opportunity:view") public ApiResponse<Opportunity> get(@PathVariable Long id){return ApiResponse.ok(opportunityService.get(id));}
    @PutMapping("/{id}") @RequirePermission("opportunity:edit") public ApiResponse<Opportunity> update(@PathVariable Long id,@Valid @RequestBody Opportunity value){return ApiResponse.ok(opportunityService.update(id,value));}
    @DeleteMapping("/{id}") @RequirePermission("opportunity:edit") public ApiResponse<Void> delete(@PathVariable Long id){opportunityService.delete(id);return ApiResponse.ok();}
    @PutMapping("/{id}/stage") @RequirePermission("opportunity:edit") public ApiResponse<Opportunity> stage(@PathVariable Long id,@Valid @RequestBody StageRequest request){return ApiResponse.ok(opportunityService.changeStage(id,request.stageCode(),request.remark()));}
    @GetMapping("/{id}/products") @RequirePermission("opportunity:view") public ApiResponse<List<OpportunityProduct>> products(@PathVariable Long id){return ApiResponse.ok(opportunityService.products(id));}
    @PostMapping("/products") @RequirePermission("opportunity:edit") public ApiResponse<OpportunityProduct> product(@RequestBody OpportunityProduct value){return ApiResponse.ok(opportunityService.addProduct(value));}
    @DeleteMapping("/products/{id}") @RequirePermission("opportunity:edit") public ApiResponse<Void> productDelete(@PathVariable Long id){opportunityService.removeProduct(id);return ApiResponse.ok();}
    @GetMapping("/{id}/competitors") @RequirePermission("opportunity:view") public ApiResponse<List<Competitor>> competitors(@PathVariable Long id){return ApiResponse.ok(opportunityService.competitors(id));}
    @PostMapping("/competitors") @RequirePermission("opportunity:edit") public ApiResponse<Competitor> competitor(@Valid @RequestBody Competitor value){return ApiResponse.ok(opportunityService.saveCompetitor(value));}
    @GetMapping("/{id}/histories") @RequirePermission("opportunity:view") public ApiResponse<List<StageHistory>> histories(@PathVariable Long id){return ApiResponse.ok(opportunityService.histories(id));}
}
