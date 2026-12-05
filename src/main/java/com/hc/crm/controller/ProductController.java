package com.hc.crm.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hc.crm.common.ApiResponse;
import com.hc.crm.domain.Product;
import com.hc.crm.security.RequirePermission;
import com.hc.crm.service.ProductService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;

/** 产品目录 REST API。 */
@RestController @RequestMapping("/api/products") @RequiredArgsConstructor
public class ProductController {
    private final ProductService productService;
    public record ProductRequest(Long id, @NotBlank(message = "产品名称不能为空") String name, String description,
                                 String specification, String unit,
                                 @NotNull(message = "产品参考单价不能为空") @DecimalMin(value = "0", message = "产品参考单价不能小于零") BigDecimal price,
                                 @NotBlank(message = "产品分类不能为空") String category, Integer status) {}

    @GetMapping @RequirePermission("product:view") public ApiResponse<IPage<Product>> page(
            @RequestParam(defaultValue="1") long current, @RequestParam(defaultValue="20") long size,
            @RequestParam(required=false) String keyword, @RequestParam(required=false) String category,
            @RequestParam(required=false) Integer status) {
        return ApiResponse.ok(productService.page(current, size, keyword, category, status));
    }
    @GetMapping("/{id}") @RequirePermission("product:view") public ApiResponse<Product> get(@PathVariable Long id) {
        return ApiResponse.ok(productService.get(id));
    }
    @PostMapping @RequirePermission("product:edit") public ApiResponse<Product> save(@Valid @RequestBody ProductRequest request) {
        Product value = new Product(); value.setId(request.id()); value.setName(request.name());
        value.setDescription(request.description()); value.setSpecification(request.specification()); value.setUnit(request.unit());
        value.setPrice(request.price()); value.setCategory(request.category()); value.setStatus(request.status());
        return ApiResponse.ok(productService.save(value));
    }
    @DeleteMapping("/{id}") @RequirePermission("product:edit") public ApiResponse<Void> delete(@PathVariable Long id) {
        productService.delete(id); return ApiResponse.ok();
    }
}
