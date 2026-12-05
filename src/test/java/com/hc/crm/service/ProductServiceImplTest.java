package com.hc.crm.service;

import com.hc.crm.common.BizException;
import com.hc.crm.domain.*;
import com.hc.crm.repository.*;
import com.hc.crm.service.impl.ProductServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 产品自动编号、编号不可变与引用删除保护。 */
@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {
    @InjectMocks ProductServiceImpl service;
    @Mock ProductMapper productMapper;
    @Mock ProductCategoryMapper categoryMapper;
    @Mock OpportunityProductMapper opportunityProductMapper;
    @Mock QuoteItemMapper quoteItemMapper;

    @Test void createGeneratesProductNoAfterInsert() {
        ProductCategory category = new ProductCategory(); category.setName("服务"); category.setStatus(1);
        when(categoryMapper.selectOne(any())).thenReturn(category);
        doAnswer(invocation -> { ((Product) invocation.getArgument(0)).setId(7L); return 1; }).when(productMapper).insert(any(Product.class));
        Product result = service.save(product(null, "咨询服务", "服务"));
        assertEquals("PRD000007", result.getProductNo());
        verify(productMapper).updateById(result);
    }

    @Test void updateKeepsOriginalProductNo() {
        Product old = product(9L, "旧产品", "服务"); old.setProductNo("PRD000009");
        when(productMapper.selectById(9L)).thenReturn(old);
        Product input = product(9L, "新产品", "服务"); input.setProductNo("PRD999999");
        Product result = service.save(input);
        assertEquals("PRD000009", result.getProductNo());
        verify(productMapper, never()).insert(any(Product.class));
    }

    @Test void opportunityReferencePreventsDelete() {
        when(productMapper.selectById(1L)).thenReturn(product(1L, "产品", "服务"));
        when(opportunityProductMapper.selectCount(any())).thenReturn(1L);
        BizException error = assertThrows(BizException.class, () -> service.delete(1L));
        assertEquals("产品已被商机引用，不能删除", error.getMessage());
        verify(productMapper, never()).deleteById(1L);
        verifyNoInteractions(quoteItemMapper);
    }

    @Test void quoteReferencePreventsDelete() {
        when(productMapper.selectById(1L)).thenReturn(product(1L, "产品", "服务"));
        when(opportunityProductMapper.selectCount(any())).thenReturn(0L);
        when(quoteItemMapper.selectCount(any())).thenReturn(1L);
        BizException error = assertThrows(BizException.class, () -> service.delete(1L));
        assertEquals("产品已被报价单引用，不能删除", error.getMessage());
        verify(productMapper, never()).deleteById(1L);
    }

    private Product product(Long id, String name, String category) {
        Product value = new Product(); value.setId(id); value.setName(name); value.setCategory(category);
        value.setPrice(BigDecimal.TEN); value.setStatus(1); return value;
    }
}
