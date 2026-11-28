package com.hc.crm.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hc.crm.common.ApiResponse;
import com.hc.crm.domain.*;
import com.hc.crm.security.RequirePermission;
import com.hc.crm.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** 回款与发票 REST API。 */
@RestController @RequestMapping("/api/payments") @RequiredArgsConstructor
public class PaymentController {
    private final PaymentService paymentService;
    @GetMapping("/plans") @RequirePermission("payment:view") public ApiResponse<IPage<PaymentPlan>> plans(@RequestParam(defaultValue="1")long current,@RequestParam(defaultValue="20")long size,@RequestParam(required=false)Long contractId,@RequestParam(required=false)String status){return ApiResponse.ok(paymentService.plans(current,size,contractId,status));}
    @PostMapping("/plans") @RequirePermission("payment:edit") public ApiResponse<PaymentPlan> plan(@Valid @RequestBody PaymentPlan value){return ApiResponse.ok(paymentService.createPlan(value));}
    @PutMapping("/plans/{id}") @RequirePermission("payment:edit") public ApiResponse<PaymentPlan> plan(@PathVariable Long id,@Valid @RequestBody PaymentPlan value){return ApiResponse.ok(paymentService.updatePlan(id,value));}
    @DeleteMapping("/plans/{id}") @RequirePermission("payment:edit") public ApiResponse<Void> delete(@PathVariable Long id){paymentService.deletePlan(id);return ApiResponse.ok();}
    @PostMapping("/records") @RequirePermission("payment:edit") public ApiResponse<PaymentRecord> receive(@Valid @RequestBody PaymentRecord value){return ApiResponse.ok(paymentService.receive(value));}
    @GetMapping("/records") @RequirePermission("payment:view") public ApiResponse<List<PaymentRecord>> records(@RequestParam(required=false)Long contractId){return ApiResponse.ok(paymentService.records(contractId));}
    @PostMapping("/invoice-titles") @RequirePermission("payment:edit") public ApiResponse<InvoiceTitle> title(@Valid @RequestBody InvoiceTitle value){return ApiResponse.ok(paymentService.saveTitle(value));}
    @GetMapping("/invoice-titles") @RequirePermission("payment:view") public ApiResponse<List<InvoiceTitle>> titles(@RequestParam(required=false)Long customerId){return ApiResponse.ok(paymentService.titles(customerId));}
    @PostMapping("/invoices") @RequirePermission("payment:edit") public ApiResponse<InvoiceRecord> invoice(@Valid @RequestBody InvoiceRecord value){return ApiResponse.ok(paymentService.saveInvoice(value));}
    @GetMapping("/invoices") @RequirePermission("payment:view") public ApiResponse<List<InvoiceRecord>> invoices(@RequestParam(required=false)Long contractId){return ApiResponse.ok(paymentService.invoices(contractId));}
}
