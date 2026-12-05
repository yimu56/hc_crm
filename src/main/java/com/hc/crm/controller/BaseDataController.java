package com.hc.crm.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hc.crm.common.ApiResponse;
import com.hc.crm.domain.*;
import com.hc.crm.security.RequirePermission;
import com.hc.crm.service.BaseDataService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** 基础信息配置 REST API。 */
@RestController @RequestMapping("/api/base-data") @RequiredArgsConstructor
public class BaseDataController {
    private final BaseDataService baseDataService;

    public record ProductCategoryRequest(Long id, @NotBlank(message = "分类名称不能为空") String name,
                                         Integer status, Integer sortOrder, String remark) {}
    public record StageRequest(Long id, String configKey, @NotBlank(message = "阶段名称不能为空") String configValue,
                               @NotNull(message = "赢率不能为空") @Min(value = 0, message = "赢率必须在0到100之间")
                               @Max(value = 100, message = "赢率必须在0到100之间") Integer winRate,
                               @NotNull(message = "预计周期不能为空") @Min(value = 0, message = "预计周期不能小于0") Integer durationDays,
                               @NotNull(message = "阶段顺序不能为空") Integer sortOrder,
                               @NotNull(message = "阶段状态不能为空") Integer status, String nextCodes) {}
    public record StageStatusRequest(@NotNull(message = "阶段ID不能为空") Long id,
                                     @NotNull(message = "阶段状态不能为空") Integer status) {}
    public record ManufacturerRequest(Long id, @NotBlank(message = "厂家名称不能为空") String name,
                                      String contactName, String contactPhone, Integer status, String remark,
                                      @NotNull(message = "绑定商机类型不能为空") List<Long> typeIds) {}
    public record OpportunityTypeRequest(Long id, @NotBlank(message = "商机类型名称不能为空") String name,
                                         Integer status, Integer sortOrder, String remark) {}
    public record ExpenseTypeRequest(Long id, @NotBlank(message = "费用类型名称不能为空") String name,
                                     @NotBlank(message = "费用方向不能为空") String direction,
                                     Integer status, Integer sortOrder, String remark) {}

    @GetMapping("/product-categories")
    public ApiResponse<List<ProductCategory>> productCategories(@RequestParam(required=false) String keyword,
                                                                 @RequestParam(required=false) Integer status) {
        return ApiResponse.ok(baseDataService.productCategories(keyword, status));
    }
    @PostMapping("/product-categories") @RequirePermission("basedata:edit")
    public ApiResponse<ProductCategory> saveProductCategory(@Valid @RequestBody ProductCategoryRequest request) {
        ProductCategory value = new ProductCategory(); value.setId(request.id()); value.setName(request.name());
        value.setStatus(request.status()); value.setSortOrder(request.sortOrder()); value.setRemark(request.remark());
        return ApiResponse.ok(baseDataService.saveProductCategory(value));
    }
    @DeleteMapping("/product-categories/{id}") @RequirePermission("basedata:edit")
    public ApiResponse<Void> deleteProductCategory(@PathVariable Long id) {
        baseDataService.deleteProductCategory(id); return ApiResponse.ok();
    }

    @GetMapping("/stages") @RequirePermission("basedata:view")
    public ApiResponse<List<SysConfig>> stages() { return ApiResponse.ok(baseDataService.stages()); }
    @PostMapping("/stages") @RequirePermission("basedata:edit")
    public ApiResponse<SysConfig> saveStage(@Valid @RequestBody StageRequest request) {
        SysConfig value = new SysConfig(); value.setId(request.id()); value.setConfigKey(request.configKey());
        value.setConfigValue(request.configValue()); value.setExtra(request.winRate() == null ? null : String.valueOf(request.winRate()));
        value.setDurationDays(request.durationDays()); value.setSortOrder(request.sortOrder());
        value.setStatus(request.status()); value.setNextCodes(request.nextCodes());
        return ApiResponse.ok(baseDataService.saveStage(value));
    }
    @PostMapping("/stages/status") @RequirePermission("basedata:edit")
    public ApiResponse<SysConfig> changeStageStatus(@Valid @RequestBody StageStatusRequest request) {
        return ApiResponse.ok(baseDataService.changeStageStatus(request.id(), request.status()));
    }

    @GetMapping("/manufacturers") @RequirePermission("basedata:view")
    public ApiResponse<IPage<Manufacturer>> manufacturers(@RequestParam(defaultValue="1") long current,
                                                           @RequestParam(defaultValue="20") long size,
                                                           @RequestParam(required=false) String keyword,
                                                           @RequestParam(required=false) Integer status) {
        return ApiResponse.ok(baseDataService.manufacturers(current, size, keyword, status));
    }
    @PostMapping("/manufacturers") @RequirePermission("basedata:edit")
    public ApiResponse<Manufacturer> saveManufacturer(@Valid @RequestBody ManufacturerRequest request) {
        Manufacturer value = new Manufacturer(); value.setId(request.id()); value.setName(request.name());
        value.setContactName(request.contactName()); value.setContactPhone(request.contactPhone());
        value.setStatus(request.status()); value.setRemark(request.remark()); value.setTypeIds(request.typeIds());
        return ApiResponse.ok(baseDataService.saveManufacturer(value));
    }
    @GetMapping("/manufacturers/{id}/types") @RequirePermission("basedata:view")
    public ApiResponse<List<OpportunityType>> manufacturerTypes(@PathVariable Long id) {
        return ApiResponse.ok(baseDataService.manufacturerTypes(id));
    }
    @DeleteMapping("/manufacturers/{id}") @RequirePermission("basedata:edit")
    public ApiResponse<Void> deleteManufacturer(@PathVariable Long id) {
        baseDataService.deleteManufacturer(id); return ApiResponse.ok();
    }

    @GetMapping("/opportunity-types") @RequirePermission("basedata:view")
    public ApiResponse<List<OpportunityType>> opportunityTypes(@RequestParam(required=false) String keyword,
                                                                @RequestParam(required=false) Integer status) {
        return ApiResponse.ok(baseDataService.opportunityTypes(keyword, status));
    }
    @PostMapping("/opportunity-types") @RequirePermission("basedata:edit")
    public ApiResponse<OpportunityType> saveOpportunityType(@Valid @RequestBody OpportunityTypeRequest request) {
        OpportunityType value = new OpportunityType(); value.setId(request.id()); value.setName(request.name());
        value.setStatus(request.status()); value.setSortOrder(request.sortOrder()); value.setRemark(request.remark());
        return ApiResponse.ok(baseDataService.saveOpportunityType(value));
    }
    @DeleteMapping("/opportunity-types/{id}") @RequirePermission("basedata:edit")
    public ApiResponse<Void> deleteOpportunityType(@PathVariable Long id) {
        baseDataService.deleteOpportunityType(id); return ApiResponse.ok();
    }

    @GetMapping("/expense-types") @RequirePermission("basedata:view")
    public ApiResponse<List<ExpenseType>> expenseTypes(@RequestParam(required=false) String keyword,
                                                        @RequestParam(required=false) String direction,
                                                        @RequestParam(required=false) Integer status) {
        return ApiResponse.ok(baseDataService.expenseTypes(keyword, direction, status));
    }
    @PostMapping("/expense-types") @RequirePermission("basedata:edit")
    public ApiResponse<ExpenseType> saveExpenseType(@Valid @RequestBody ExpenseTypeRequest request) {
        ExpenseType value = new ExpenseType(); value.setId(request.id()); value.setName(request.name());
        value.setDirection(request.direction()); value.setStatus(request.status());
        value.setSortOrder(request.sortOrder()); value.setRemark(request.remark());
        return ApiResponse.ok(baseDataService.saveExpenseType(value));
    }
    @DeleteMapping("/expense-types/{id}") @RequirePermission("basedata:edit")
    public ApiResponse<Void> deleteExpenseType(@PathVariable Long id) {
        baseDataService.deleteExpenseType(id); return ApiResponse.ok();
    }
}
