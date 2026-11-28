package com.hc.crm.service.impl;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hc.crm.common.BizException;
import com.hc.crm.domain.Product;
import com.hc.crm.repository.ProductMapper;
import com.hc.crm.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
/** 产品目录实现。 */
@Service @RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {
    private final ProductMapper productMapper;
    @Override public IPage<Product> page(long current,long size,String keyword,String category){return productMapper.selectPage(new Page<>(current,size),Wrappers.<Product>lambdaQuery().and(keyword!=null&&!keyword.isBlank(),q->q.like(Product::getName,keyword).or().like(Product::getSpecification,keyword)).eq(category!=null&&!category.isBlank(),Product::getCategory,category).orderByDesc(Product::getId));}
    @Override public Product save(Product product){if(product.getId()==null)productMapper.insert(product);else{if(productMapper.selectById(product.getId())==null)throw new BizException("产品不存在");productMapper.updateById(product);}return product;}
    @Override public void delete(Long id){productMapper.deleteById(id);}
}
