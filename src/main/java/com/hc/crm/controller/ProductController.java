package com.hc.crm.controller;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hc.crm.common.ApiResponse;
import com.hc.crm.domain.Product;
import com.hc.crm.security.RequirePermission;
import com.hc.crm.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
/** 产品目录 REST API。 */
@RestController @RequestMapping("/api/products") @RequiredArgsConstructor
public class ProductController {
    private final ProductService productService;
    @GetMapping @RequirePermission("product:view") public ApiResponse<IPage<Product>> page(@RequestParam(defaultValue="1")long current,@RequestParam(defaultValue="100")long size,@RequestParam(required=false)String keyword,@RequestParam(required=false)String category){return ApiResponse.ok(productService.page(current,size,keyword,category));}
    @PostMapping @RequirePermission("product:edit") public ApiResponse<Product> save(@Valid @RequestBody Product value){return ApiResponse.ok(productService.save(value));}
    @DeleteMapping("/{id}") @RequirePermission("product:edit") public ApiResponse<Void> delete(@PathVariable Long id){productService.delete(id);return ApiResponse.ok();}
}
