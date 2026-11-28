package com.hc.crm.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hc.crm.common.ApiResponse;
import com.hc.crm.domain.*;
import com.hc.crm.security.RequirePermission;
import com.hc.crm.service.CustomerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.*;

/** 客户、联系人及 360 视图 REST API。 */
@RestController @RequestMapping("/api/customers") @RequiredArgsConstructor
public class CustomerController {
    private final CustomerService customerService;
    public record CollaboratorRequest(Long userId){}
    @GetMapping @RequirePermission("customer:view") public ApiResponse<IPage<Customer>> page(@RequestParam(defaultValue="1")long current,@RequestParam(defaultValue="20")long size,@RequestParam(required=false)String keyword,@RequestParam(required=false)String level,@RequestParam(required=false)Long ownerId){return ApiResponse.ok(customerService.page(current,size,keyword,level,ownerId));}
    @PostMapping @RequirePermission("customer:edit") public ApiResponse<Customer> create(@Valid @RequestBody Customer value){return ApiResponse.ok(customerService.create(value));}
    @GetMapping("/{id}") @RequirePermission("customer:view") public ApiResponse<Customer> get(@PathVariable Long id){return ApiResponse.ok(customerService.get(id));}
    @PutMapping("/{id}") @RequirePermission("customer:edit") public ApiResponse<Customer> update(@PathVariable Long id,@Valid @RequestBody Customer value){return ApiResponse.ok(customerService.update(id,value));}
    @DeleteMapping("/{id}") @RequirePermission("customer:edit") public ApiResponse<Void> delete(@PathVariable Long id){customerService.delete(id);return ApiResponse.ok();}
    @GetMapping("/{id}/contacts") @RequirePermission("customer:view") public ApiResponse<List<Contact>> contacts(@PathVariable Long id){return ApiResponse.ok(customerService.contacts(id));}
    @PostMapping("/contacts") @RequirePermission("customer:edit") public ApiResponse<Contact> contact(@Valid @RequestBody Contact value){return ApiResponse.ok(customerService.saveContact(value));}
    @DeleteMapping("/contacts/{id}") @RequirePermission("customer:edit") public ApiResponse<Void> deleteContact(@PathVariable Long id){customerService.deleteContact(id);return ApiResponse.ok();}
    @PostMapping("/{id}/collaborators") @RequirePermission("customer:edit") public ApiResponse<Void> collaborator(@PathVariable Long id,@RequestBody CollaboratorRequest request){customerService.addCollaborator(id,request.userId());return ApiResponse.ok();}
    @GetMapping("/{id}/360") @RequirePermission("customer:view") public ApiResponse<Map<String,Object>> view360(@PathVariable Long id){return ApiResponse.ok(customerService.view360(id));}
}
