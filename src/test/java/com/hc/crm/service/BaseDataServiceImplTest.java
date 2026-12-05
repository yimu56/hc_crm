package com.hc.crm.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.hc.crm.common.BizException;
import com.hc.crm.domain.*;
import com.hc.crm.repository.*;
import com.hc.crm.service.impl.BaseDataServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 基础配置的阶段、厂家绑定、分类同步及费用唯一性校验。 */
@ExtendWith(MockitoExtension.class)
class BaseDataServiceImplTest {
    @BeforeAll static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), Product.class);
    }
    @InjectMocks BaseDataServiceImpl service;
    @Mock ProductCategoryMapper categoryMapper;
    @Mock ProductMapper productMapper;
    @Mock SysConfigMapper configMapper;
    @Mock ManufacturerMapper manufacturerMapper;
    @Mock OpportunityTypeMapper opportunityTypeMapper;
    @Mock ManufacturerOpportunityTypeMapper relationMapper;
    @Mock ExpenseTypeMapper expenseTypeMapper;

    @Test void stageRejectsInvalidCodeAndWinRate() {
        SysConfig invalidCode = stage("bad", "阶段", 10); invalidCode.setSortOrder(1);
        assertThrows(BizException.class, () -> service.saveStage(invalidCode));
        SysConfig invalidRate = stage("VALID", "阶段", 101); invalidRate.setSortOrder(1);
        assertThrows(BizException.class, () -> service.saveStage(invalidRate));
        verifyNoInteractions(configMapper);
    }

    @Test void stageRejectsSelfAsNextCode() {
        SysConfig value = stage("QUALIFIED", "方案确认", 30); value.setSortOrder(2); value.setNextCodes("QUALIFIED");
        BizException error = assertThrows(BizException.class, () -> service.saveStage(value));
        assertEquals("后续阶段不能包含自身", error.getMessage());
        verify(configMapper, never()).insert(any(SysConfig.class));
    }

    @Test void terminalStageCannotBeDisabled() {
        SysConfig won = stage("WON", "赢单", 100); won.setId(5L); won.setConfigType("SALES_STAGE");
        when(configMapper.selectById(5L)).thenReturn(won);
        assertThrows(BizException.class, () -> service.changeStageStatus(5L, 0));
        verify(configMapper, never()).updateById(any(SysConfig.class));
    }

    @Test void stageUpdateKeepsCodeAndStoresWinRateAsExtra() {
        SysConfig old = stage("QUALIFIED", "方案确认", 30); old.setId(2L); old.setConfigType("SALES_STAGE");
        when(configMapper.selectById(2L)).thenReturn(old);
        SysConfig input = stage("CHANGED", "方案确认更新", 45); input.setId(2L); input.setSortOrder(2);
        SysConfig result = service.saveStage(input);
        assertEquals("QUALIFIED", result.getConfigKey()); assertEquals("45", result.getExtra());
        verify(configMapper).updateById(input);
    }

    @Test void manufacturerCreateGeneratesCodeAndDeduplicatesBindings() {
        when(opportunityTypeMapper.selectById(1L)).thenReturn(type(1L, 1));
        when(opportunityTypeMapper.selectById(2L)).thenReturn(type(2L, 1));
        doAnswer(invocation -> { ((Manufacturer) invocation.getArgument(0)).setId(12L); return 1; })
                .when(manufacturerMapper).insert(any(Manufacturer.class));
        Manufacturer value = new Manufacturer(); value.setName("厂家A"); value.setTypeIds(List.of(1L, 1L, 2L));
        Manufacturer result = service.saveManufacturer(value);
        assertEquals("MFR000012", result.getCode()); assertEquals(List.of(1L, 2L), result.getTypeIds());
        verify(relationMapper, times(2)).insert(any(ManufacturerOpportunityType.class));
    }

    @Test void manufacturerUpdateTogglesExistingRelationsWithoutRebuilding() {
        Manufacturer old = new Manufacturer(); old.setId(5L); old.setName("厂家A"); old.setCode("MFR000005");
        when(manufacturerMapper.selectById(5L)).thenReturn(old);
        when(opportunityTypeMapper.selectById(2L)).thenReturn(type(2L, 1));
        ManufacturerOpportunityType removed = relation(5L, 1L, 1);
        ManufacturerOpportunityType restored = relation(5L, 2L, 0);
        when(relationMapper.selectList(any())).thenReturn(List.of(removed, restored));
        Manufacturer value = new Manufacturer(); value.setId(5L); value.setName("厂家A"); value.setTypeIds(List.of(2L));
        Manufacturer result = service.saveManufacturer(value);
        assertEquals("MFR000005", result.getCode()); assertEquals(0, removed.getEnabled()); assertEquals(1, restored.getEnabled());
        verify(relationMapper, times(2)).updateById(any(ManufacturerOpportunityType.class));
        verify(relationMapper, never()).insert(any(ManufacturerOpportunityType.class));
    }

    @Test void disabledTypeCannotBeBound() {
        when(opportunityTypeMapper.selectById(1L)).thenReturn(type(1L, 0));
        Manufacturer value = new Manufacturer(); value.setName("厂家A"); value.setTypeIds(List.of(1L));
        assertThrows(BizException.class, () -> service.saveManufacturer(value));
        verify(manufacturerMapper, never()).insert(any(Manufacturer.class));
    }

    @Test void activeBindingPreventsManufacturerDelete() {
        Manufacturer old = new Manufacturer(); old.setId(5L); old.setStatus(1);
        when(manufacturerMapper.selectById(5L)).thenReturn(old); when(relationMapper.selectCount(any())).thenReturn(1L);
        assertThrows(BizException.class, () -> service.deleteManufacturer(5L));
        verify(manufacturerMapper, never()).deleteById(5L);
    }

    @Test void disabledManufacturerHasNoAvailableTypes() {
        Manufacturer old = new Manufacturer(); old.setId(5L); old.setStatus(0);
        when(manufacturerMapper.selectById(5L)).thenReturn(old);
        assertThrows(BizException.class, () -> service.manufacturerTypes(5L));
        verifyNoInteractions(relationMapper, opportunityTypeMapper);
    }

    @Test void categoryRenameUpdatesProducts() {
        ProductCategory old = new ProductCategory(); old.setId(1L); old.setName("服务"); old.setStatus(1);
        when(categoryMapper.selectById(1L)).thenReturn(old);
        ProductCategory value = new ProductCategory(); value.setId(1L); value.setName("专业服务"); value.setStatus(1);
        service.saveProductCategory(value);
        verify(productMapper).update(isNull(), any());
    }

    @Test void expenseRejectsInvalidDirection() {
        ExpenseType value = expense("其他", "OTHER");
        assertThrows(BizException.class, () -> service.saveExpenseType(value));
        verifyNoInteractions(expenseTypeMapper);
    }

    @Test void expenseAllowsSameNameInDifferentDirection() {
        doAnswer(invocation -> { ((ExpenseType) invocation.getArgument(0)).setId(4L); return 1; })
                .when(expenseTypeMapper).insert(any(ExpenseType.class));
        ExpenseType result = service.saveExpenseType(expense("服务费", "INCOME"));
        assertEquals("EXP000004", result.getCode());
    }

    @Test void expenseRejectsDuplicateNameWithinDirection() {
        when(expenseTypeMapper.selectCount(any())).thenReturn(1L);
        assertThrows(BizException.class, () -> service.saveExpenseType(expense("服务费", "EXPENSE")));
        verify(expenseTypeMapper, never()).insert(any(ExpenseType.class));
    }

    private SysConfig stage(String code, String name, int winRate) {
        SysConfig value = new SysConfig(); value.setConfigKey(code); value.setConfigValue(name);
        value.setExtra(String.valueOf(winRate)); value.setDurationDays(7); value.setStatus(1); return value;
    }
    private OpportunityType type(Long id, Integer status) {
        OpportunityType value = new OpportunityType(); value.setId(id); value.setName("类型" + id); value.setStatus(status); return value;
    }
    private ManufacturerOpportunityType relation(Long manufacturerId, Long typeId, Integer enabled) {
        ManufacturerOpportunityType value = new ManufacturerOpportunityType(); value.setId(typeId);
        value.setManufacturerId(manufacturerId); value.setTypeId(typeId); value.setEnabled(enabled); return value;
    }
    private ExpenseType expense(String name, String direction) {
        ExpenseType value = new ExpenseType(); value.setName(name); value.setDirection(direction); value.setStatus(1); return value;
    }
}
