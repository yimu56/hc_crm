package com.hc.crm.service;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hc.crm.domain.Product;
/** 产品目录服务。 */
public interface ProductService {
    IPage<Product> page(long current, long size, String keyword, String category, Integer status);
    Product get(Long id);
    Product save(Product product);
    void delete(Long id);
}
