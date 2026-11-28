package com.hc.crm.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.apache.ibatis.reflection.MetaObject;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.*;
import java.time.LocalDateTime;

/** MyBatis-Plus 分页、逻辑删除和公共字段填充配置。 */
@Configuration
@MapperScan("com.hc.crm.repository")
public class MybatisConfig implements MetaObjectHandler {
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        PaginationInnerInterceptor page = new PaginationInnerInterceptor(DbType.MYSQL);
        page.setMaxLimit(500L);
        interceptor.addInnerInterceptor(page);
        return interceptor;
    }
    @Override public void insertFill(MetaObject metaObject) {
        strictInsertFill(metaObject, "createdAt", LocalDateTime.class, LocalDateTime.now());
        strictInsertFill(metaObject, "updatedAt", LocalDateTime.class, LocalDateTime.now());
        if (metaObject.getValue("tenantId") == null) setFieldValByName("tenantId", 1L, metaObject);
        if (metaObject.getValue("deleted") == null) setFieldValByName("deleted", 0, metaObject);
    }
    @Override public void updateFill(MetaObject metaObject) { strictUpdateFill(metaObject, "updatedAt", LocalDateTime.class, LocalDateTime.now()); }
}
