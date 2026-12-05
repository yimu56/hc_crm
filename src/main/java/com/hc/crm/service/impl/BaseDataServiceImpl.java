package com.hc.crm.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hc.crm.common.BizException;
import com.hc.crm.domain.*;
import com.hc.crm.repository.*;
import com.hc.crm.service.BaseDataService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 基础信息配置实现。 */
@Service @RequiredArgsConstructor
public class BaseDataServiceImpl implements BaseDataService {
    private static final String SALES_STAGE = "SALES_STAGE";
    private static final Set<String> DIRECTIONS = Set.of("INCOME", "EXPENSE");
    private final ProductCategoryMapper categoryMapper;
    private final ProductMapper productMapper;
    private final SysConfigMapper configMapper;
    private final ManufacturerMapper manufacturerMapper;
    private final OpportunityTypeMapper opportunityTypeMapper;
    private final ManufacturerOpportunityTypeMapper relationMapper;
    private final ExpenseTypeMapper expenseTypeMapper;

    @Override public List<ProductCategory> productCategories(String keyword, Integer status) {
        return categoryMapper.selectList(Wrappers.<ProductCategory>lambdaQuery()
                .like(hasText(keyword), ProductCategory::getName, keyword)
                .eq(status != null, ProductCategory::getStatus, status)
                .orderByAsc(ProductCategory::getSortOrder).orderByAsc(ProductCategory::getId));
    }

    @Override @Transactional public ProductCategory saveProductCategory(ProductCategory value) {
        value.setName(requiredText(value.getName(), "分类名称不能为空")); defaultStatusAndSort(value.getStatus(), value.getSortOrder(), value::setStatus, value::setSortOrder);
        ProductCategory old = value.getId() == null ? null : requireCategory(value.getId());
        if (categoryMapper.selectCount(Wrappers.<ProductCategory>lambdaQuery().eq(ProductCategory::getName, value.getName())
                .ne(old != null, ProductCategory::getId, value.getId())) > 0) throw new BizException("产品分类名称已存在");
        try {
            if (old == null) { value.setId(null); categoryMapper.insert(value); }
            else {
                categoryMapper.updateById(value);
                if (!Objects.equals(old.getName(), value.getName())) {
                    productMapper.update(null, Wrappers.<Product>lambdaUpdate().set(Product::getCategory, value.getName())
                            .eq(Product::getCategory, old.getName()));
                }
            }
            return value;
        } catch (DuplicateKeyException e) { throw new BizException("产品分类名称已存在"); }
    }

    @Override public void deleteProductCategory(Long id) {
        ProductCategory old = requireCategory(id);
        if (productMapper.selectCount(Wrappers.<Product>lambdaQuery().eq(Product::getCategory, old.getName())) > 0)
            throw new BizException("该分类下存在产品，不能删除");
        categoryMapper.deleteById(id);
    }

    @Override public List<SysConfig> stages() {
        return configMapper.selectList(Wrappers.<SysConfig>lambdaQuery().eq(SysConfig::getConfigType, SALES_STAGE)
                .orderByAsc(SysConfig::getSortOrder).orderByAsc(SysConfig::getId));
    }

    @Override public SysConfig saveStage(SysConfig value) {
        SysConfig old = value.getId() == null ? null : requireStage(value.getId());
        String code = old == null ? requiredText(value.getConfigKey(), "阶段编码不能为空") : old.getConfigKey();
        if (!code.matches("^[A-Z][A-Z0-9_]{1,31}$")) throw new BizException("阶段编码格式不正确");
        value.setConfigKey(code); value.setConfigValue(requiredText(value.getConfigValue(), "阶段名称不能为空"));
        int winRate = parseWinRate(value.getExtra());
        if (value.getDurationDays() == null || value.getDurationDays() < 0) throw new BizException("预计周期不能小于0");
        if (value.getSortOrder() == null) throw new BizException("阶段顺序不能为空");
        if (value.getStatus() == null) value.setStatus(1);
        checkStatus(value.getStatus());
        if (Set.of("WON", "LOST").contains(code) && value.getStatus() != 1) throw new BizException("赢单和输单阶段不能禁用");
        if (configMapper.selectCount(Wrappers.<SysConfig>lambdaQuery().eq(SysConfig::getConfigType, SALES_STAGE)
                .eq(SysConfig::getConfigValue, value.getConfigValue()).ne(old != null, SysConfig::getId, value.getId())) > 0)
            throw new BizException("阶段名称已存在");
        if (configMapper.selectCount(Wrappers.<SysConfig>lambdaQuery().eq(SysConfig::getConfigType, SALES_STAGE)
                .eq(SysConfig::getSortOrder, value.getSortOrder()).ne(old != null, SysConfig::getId, value.getId())) > 0)
            throw new BizException("阶段顺序已存在");
        value.setNextCodes(normalizeNextCodes(value.getNextCodes(), code));
        value.setConfigType(SALES_STAGE); value.setExtra(String.valueOf(winRate));
        try {
            if (old == null) { value.setId(null); configMapper.insert(value); }
            else configMapper.updateById(value);
            return value;
        } catch (DuplicateKeyException e) { throw new BizException("阶段编码、名称或顺序已存在"); }
    }

    @Override public SysConfig changeStageStatus(Long id, Integer status) {
        if (status == null) throw new BizException("阶段状态不能为空");
        checkStatus(status); SysConfig old = requireStage(id);
        if (Set.of("WON", "LOST").contains(old.getConfigKey()) && status != 1) throw new BizException("赢单和输单阶段不能禁用");
        SysConfig value = new SysConfig(); value.setId(id); value.setStatus(status); configMapper.updateById(value);
        old.setStatus(status); return old;
    }

    @Override public IPage<Manufacturer> manufacturers(long current, long size, String keyword, Integer status) {
        IPage<Manufacturer> result = manufacturerMapper.selectPage(new Page<>(current, size), Wrappers.<Manufacturer>lambdaQuery()
                .and(hasText(keyword), q -> q.like(Manufacturer::getName, keyword).or().like(Manufacturer::getCode, keyword)
                        .or().like(Manufacturer::getContactName, keyword))
                .eq(status != null, Manufacturer::getStatus, status).orderByDesc(Manufacturer::getId));
        result.getRecords().forEach(this::fillTypeIds); return result;
    }

    @Override @Transactional public Manufacturer saveManufacturer(Manufacturer value) {
        value.setName(requiredText(value.getName(), "厂家名称不能为空")); if (value.getStatus() == null) value.setStatus(1); checkStatus(value.getStatus());
        Manufacturer old = value.getId() == null ? null : requireManufacturer(value.getId());
        if (manufacturerMapper.selectCount(Wrappers.<Manufacturer>lambdaQuery().eq(Manufacturer::getName, value.getName())
                .ne(old != null, Manufacturer::getId, value.getId())) > 0) throw new BizException("厂家名称已存在");
        List<Long> typeIds = validateTypeIds(value.getTypeIds());
        try {
            if (old == null) {
                value.setId(null); value.setCode(null); manufacturerMapper.insert(value);
                value.setCode(String.format("MFR%06d", value.getId())); manufacturerMapper.updateById(value);
            } else { value.setCode(old.getCode()); manufacturerMapper.updateById(value); }
            syncRelations(value.getId(), typeIds); value.setTypeIds(typeIds); return value;
        } catch (DuplicateKeyException e) { throw new BizException("厂家名称、编号或绑定关系已存在"); }
    }

    @Override public List<OpportunityType> manufacturerTypes(Long manufacturerId) {
        Manufacturer manufacturer = requireManufacturer(manufacturerId);
        if (!Integer.valueOf(1).equals(manufacturer.getStatus())) throw new BizException("厂家已禁用");
        List<Long> ids = relationMapper.selectList(Wrappers.<ManufacturerOpportunityType>lambdaQuery()
                        .eq(ManufacturerOpportunityType::getManufacturerId, manufacturerId)
                        .eq(ManufacturerOpportunityType::getEnabled, 1))
                .stream().map(ManufacturerOpportunityType::getTypeId).toList();
        if (ids.isEmpty()) return List.of();
        return opportunityTypeMapper.selectList(Wrappers.<OpportunityType>lambdaQuery().in(OpportunityType::getId, ids)
                .eq(OpportunityType::getStatus, 1).orderByAsc(OpportunityType::getSortOrder).orderByAsc(OpportunityType::getId));
    }

    @Override public void deleteManufacturer(Long id) {
        requireManufacturer(id);
        if (relationMapper.selectCount(Wrappers.<ManufacturerOpportunityType>lambdaQuery()
                .eq(ManufacturerOpportunityType::getManufacturerId, id).eq(ManufacturerOpportunityType::getEnabled, 1)) > 0)
            throw new BizException("厂家存在启用的商机类型绑定，不能删除");
        manufacturerMapper.deleteById(id);
    }

    @Override public List<OpportunityType> opportunityTypes(String keyword, Integer status) {
        return opportunityTypeMapper.selectList(Wrappers.<OpportunityType>lambdaQuery()
                .like(hasText(keyword), OpportunityType::getName, keyword)
                .eq(status != null, OpportunityType::getStatus, status)
                .orderByAsc(OpportunityType::getSortOrder).orderByAsc(OpportunityType::getId));
    }

    @Override @Transactional public OpportunityType saveOpportunityType(OpportunityType value) {
        value.setName(requiredText(value.getName(), "商机类型名称不能为空")); if (value.getStatus() == null) value.setStatus(1); checkStatus(value.getStatus());
        if (value.getSortOrder() == null) value.setSortOrder(0);
        OpportunityType old = value.getId() == null ? null : requireOpportunityType(value.getId());
        if (opportunityTypeMapper.selectCount(Wrappers.<OpportunityType>lambdaQuery().eq(OpportunityType::getName, value.getName())
                .ne(old != null, OpportunityType::getId, value.getId())) > 0) throw new BizException("商机类型名称已存在");
        try {
            if (old == null) {
                value.setId(null); value.setCode(null); opportunityTypeMapper.insert(value);
                value.setCode(String.format("OT%06d", value.getId())); opportunityTypeMapper.updateById(value);
            } else { value.setCode(old.getCode()); opportunityTypeMapper.updateById(value); }
            return value;
        } catch (DuplicateKeyException e) { throw new BizException("商机类型名称或编号已存在"); }
    }

    @Override public void deleteOpportunityType(Long id) {
        requireOpportunityType(id);
        if (relationMapper.selectCount(Wrappers.<ManufacturerOpportunityType>lambdaQuery()
                .eq(ManufacturerOpportunityType::getTypeId, id).eq(ManufacturerOpportunityType::getEnabled, 1)) > 0)
            throw new BizException("商机类型存在启用的厂家绑定，不能删除");
        opportunityTypeMapper.deleteById(id);
    }

    @Override public List<ExpenseType> expenseTypes(String keyword, String direction, Integer status) {
        if (hasText(direction) && !DIRECTIONS.contains(direction)) throw new BizException("费用方向仅支持 INCOME 或 EXPENSE");
        return expenseTypeMapper.selectList(Wrappers.<ExpenseType>lambdaQuery()
                .like(hasText(keyword), ExpenseType::getName, keyword)
                .eq(hasText(direction), ExpenseType::getDirection, direction)
                .eq(status != null, ExpenseType::getStatus, status)
                .orderByAsc(ExpenseType::getSortOrder).orderByAsc(ExpenseType::getId));
    }

    @Override @Transactional public ExpenseType saveExpenseType(ExpenseType value) {
        value.setName(requiredText(value.getName(), "费用类型名称不能为空"));
        if (!DIRECTIONS.contains(value.getDirection())) throw new BizException("费用方向仅支持 INCOME 或 EXPENSE");
        if (value.getStatus() == null) value.setStatus(1); checkStatus(value.getStatus()); if (value.getSortOrder() == null) value.setSortOrder(0);
        ExpenseType old = value.getId() == null ? null : requireExpenseType(value.getId());
        if (expenseTypeMapper.selectCount(Wrappers.<ExpenseType>lambdaQuery().eq(ExpenseType::getName, value.getName())
                .eq(ExpenseType::getDirection, value.getDirection()).ne(old != null, ExpenseType::getId, value.getId())) > 0)
            throw new BizException("相同收支方向下费用类型名称已存在");
        try {
            if (old == null) {
                value.setId(null); value.setCode(null); expenseTypeMapper.insert(value);
                value.setCode(String.format("EXP%06d", value.getId())); expenseTypeMapper.updateById(value);
            } else { value.setCode(old.getCode()); expenseTypeMapper.updateById(value); }
            return value;
        } catch (DuplicateKeyException e) { throw new BizException("费用类型名称或编号已存在"); }
    }

    @Override public void deleteExpenseType(Long id) { requireExpenseType(id); expenseTypeMapper.deleteById(id); }

    private List<Long> validateTypeIds(List<Long> input) {
        if (input == null) throw new BizException("绑定商机类型不能为空");
        if (input.stream().anyMatch(Objects::isNull)) throw new BizException("商机类型ID不能为空");
        List<Long> ids = input.stream().distinct().toList();
        for (Long id : ids) {
            OpportunityType type = opportunityTypeMapper.selectById(id);
            if (type == null) throw new BizException("商机类型不存在");
            if (!Integer.valueOf(1).equals(type.getStatus())) throw new BizException("只能绑定已启用的商机类型");
        }
        return ids;
    }

    private void syncRelations(Long manufacturerId, List<Long> typeIds) {
        Set<Long> desired = new HashSet<>(typeIds);
        List<ManufacturerOpportunityType> existing = relationMapper.selectList(Wrappers.<ManufacturerOpportunityType>lambdaQuery()
                .eq(ManufacturerOpportunityType::getManufacturerId, manufacturerId));
        Map<Long, ManufacturerOpportunityType> byType = existing.stream().collect(Collectors.toMap(
                ManufacturerOpportunityType::getTypeId, Function.identity(), (a, b) -> a));
        for (ManufacturerOpportunityType relation : existing) {
            int enabled = desired.contains(relation.getTypeId()) ? 1 : 0;
            if (!Integer.valueOf(enabled).equals(relation.getEnabled())) { relation.setEnabled(enabled); relationMapper.updateById(relation); }
        }
        for (Long typeId : typeIds) if (!byType.containsKey(typeId)) {
            ManufacturerOpportunityType relation = new ManufacturerOpportunityType();
            relation.setManufacturerId(manufacturerId); relation.setTypeId(typeId); relation.setEnabled(1); relationMapper.insert(relation);
        }
    }

    private void fillTypeIds(Manufacturer manufacturer) {
        manufacturer.setTypeIds(relationMapper.selectList(Wrappers.<ManufacturerOpportunityType>lambdaQuery()
                        .eq(ManufacturerOpportunityType::getManufacturerId, manufacturer.getId())
                        .eq(ManufacturerOpportunityType::getEnabled, 1))
                .stream().map(ManufacturerOpportunityType::getTypeId).distinct().toList());
    }

    private String normalizeNextCodes(String nextCodes, String ownCode) {
        if (!hasText(nextCodes)) return null;
        List<String> codes = Arrays.stream(nextCodes.split(",")).map(String::trim).filter(this::hasText).distinct().toList();
        for (String code : codes) {
            if (code.equals(ownCode)) throw new BizException("后续阶段不能包含自身");
            if (configMapper.selectCount(Wrappers.<SysConfig>lambdaQuery().eq(SysConfig::getConfigType, SALES_STAGE)
                    .eq(SysConfig::getConfigKey, code)) == 0) throw new BizException("后续阶段不存在：" + code);
        }
        return String.join(",", codes);
    }

    private int parseWinRate(String extra) {
        try { int value = Integer.parseInt(extra); if (value < 0 || value > 100) throw new BizException("赢率必须在0到100之间"); return value; }
        catch (NumberFormatException e) { throw new BizException("赢率必须在0到100之间"); }
    }
    private void defaultStatusAndSort(Integer status, Integer sortOrder, java.util.function.Consumer<Integer> statusSetter, java.util.function.Consumer<Integer> sortSetter) {
        statusSetter.accept(status == null ? 1 : status); sortSetter.accept(sortOrder == null ? 0 : sortOrder); checkStatus(status == null ? 1 : status);
    }
    private void checkStatus(Integer status) { if (status != 0 && status != 1) throw new BizException("状态只能为0或1"); }
    private String requiredText(String value, String message) { if (!hasText(value)) throw new BizException(message); return value.trim(); }
    private boolean hasText(String value) { return value != null && !value.isBlank(); }
    private ProductCategory requireCategory(Long id) { ProductCategory value = categoryMapper.selectById(id); if (value == null) throw new BizException("产品分类不存在"); return value; }
    private SysConfig requireStage(Long id) { SysConfig value = configMapper.selectById(id); if (value == null || !SALES_STAGE.equals(value.getConfigType())) throw new BizException("销售阶段不存在"); return value; }
    private Manufacturer requireManufacturer(Long id) { Manufacturer value = manufacturerMapper.selectById(id); if (value == null) throw new BizException("厂家不存在"); return value; }
    private OpportunityType requireOpportunityType(Long id) { OpportunityType value = opportunityTypeMapper.selectById(id); if (value == null) throw new BizException("商机类型不存在"); return value; }
    private ExpenseType requireExpenseType(Long id) { ExpenseType value = expenseTypeMapper.selectById(id); if (value == null) throw new BizException("费用类型不存在"); return value; }
}
