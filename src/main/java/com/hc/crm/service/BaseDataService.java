package com.hc.crm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hc.crm.domain.*;
import java.util.List;

/** 产品分类、销售阶段、厂家、商机类型和费用类型配置服务。 */
public interface BaseDataService {
    List<ProductCategory> productCategories(String keyword, Integer status);
    ProductCategory saveProductCategory(ProductCategory value);
    void deleteProductCategory(Long id);
    List<SysConfig> stages();
    SysConfig saveStage(SysConfig value);
    SysConfig changeStageStatus(Long id, Integer status);
    IPage<Manufacturer> manufacturers(long current, long size, String keyword, Integer status);
    Manufacturer saveManufacturer(Manufacturer value);
    List<OpportunityType> manufacturerTypes(Long manufacturerId);
    void deleteManufacturer(Long id);
    List<OpportunityType> opportunityTypes(String keyword, Integer status);
    OpportunityType saveOpportunityType(OpportunityType value);
    void deleteOpportunityType(Long id);
    List<ExpenseType> expenseTypes(String keyword, String direction, Integer status);
    ExpenseType saveExpenseType(ExpenseType value);
    void deleteExpenseType(Long id);
}
