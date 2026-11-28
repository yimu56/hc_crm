package com.hc.crm.security;

import java.lang.annotation.*;

/** 标注控制器方法所需的菜单权限。 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequirePermission { String value(); }
