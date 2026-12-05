package com.hc.crm.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hc.crm.common.BizException;
import com.hc.crm.domain.OpportunityProduct;
import com.hc.crm.domain.Product;
import com.hc.crm.domain.ProductCategory;
import com.hc.crm.domain.QuoteItem;
import com.hc.crm.repository.OpportunityProductMapper;
import com.hc.crm.repository.ProductCategoryMapper;
import com.hc.crm.repository.ProductMapper;
import com.hc.crm.repository.QuoteItemMapper;
import com.hc.crm.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Objects;

/** 产品目录实现。 */
@Service @RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {
    private final ProductMapper productMapper;
    private final ProductCategoryMapper categoryMapper;
    private final OpportunityProductMapper opportunityProductMapper;
    private final QuoteItemMapper quoteItemMapper;

    @Override public IPage<Product> page(long current, long size, String keyword, String category, Integer status) {
        return productMapper.selectPage(new Page<>(current, size), Wrappers.<Product>lambdaQuery()
                .and(keyword != null && !keyword.isBlank(), q -> q.like(Product::getName, keyword)
                        .or().like(Product::getProductNo, keyword).or().like(Product::getSpecification, keyword))
                .eq(category != null && !category.isBlank(), Product::getCategory, category)
                .eq(status != null, Product::getStatus, status).orderByDesc(Product::getId));
    }

    @Override public Product get(Long id) { return require(id); }

    @Override @Transactional public Product save(Product product) {
        product.setName(product.getName().trim());
        product.setCategory(product.getCategory().trim());
        if (product.getStatus() == null) product.setStatus(1);
        if (product.getStatus() != 0 && product.getStatus() != 1) throw new BizException("产品状态只能为启用或禁用");
        Product old = product.getId() == null ? null : require(product.getId());
        if (productMapper.selectCount(Wrappers.<Product>lambdaQuery().eq(Product::getName, product.getName())
                .ne(old != null, Product::getId, product.getId())) > 0) throw new BizException("产品名称已存在");
        validateCategory(product.getCategory(), old == null ? null : old.getCategory());
        try {
            if (old == null) {
                product.setId(null); product.setProductNo(null); productMapper.insert(product);
                product.setProductNo(String.format("PRD%06d", product.getId())); productMapper.updateById(product);
                return product;
            }
            product.setProductNo(old.getProductNo()); productMapper.updateById(product); return require(product.getId());
        } catch (DuplicateKeyException e) {
            throw new BizException("产品名称或编号已存在");
        }
    }

    @Override public void delete(Long id) {
        require(id);
        if (opportunityProductMapper.selectCount(Wrappers.<OpportunityProduct>lambdaQuery().eq(OpportunityProduct::getProductId, id)) > 0)
            throw new BizException("产品已被商机引用，不能删除");
        if (quoteItemMapper.selectCount(Wrappers.<QuoteItem>lambdaQuery().eq(QuoteItem::getProductId, id)) > 0)
            throw new BizException("产品已被报价单引用，不能删除");
        productMapper.deleteById(id);
    }

    private void validateCategory(String category, String originalCategory) {
        if (Objects.equals(category, originalCategory)) return;
        ProductCategory value = categoryMapper.selectOne(Wrappers.<ProductCategory>lambdaQuery()
                .eq(ProductCategory::getName, category).last("LIMIT 1"));
        if (value == null) throw new BizException("产品分类不存在");
        if (!Integer.valueOf(1).equals(value.getStatus())) throw new BizException("产品分类已禁用");
    }

    private Product require(Long id) {
        Product value = productMapper.selectById(id);
        if (value == null) throw new BizException("产品不存在");
        return value;
    }
}
