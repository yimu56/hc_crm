-- 基础信息配置模块幂等升级：无需 CREATE ROUTINE 权限，可重复执行。
USE hc_crm;

SET @p1_sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `sys_config` ADD COLUMN `status` TINYINT NOT NULL DEFAULT 1', 'SELECT 1')
  FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'sys_config' AND column_name = 'status');
PREPARE p1_stmt FROM @p1_sql; EXECUTE p1_stmt; DEALLOCATE PREPARE p1_stmt;
SET @p1_sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `sys_config` ADD COLUMN `duration_days` INT NOT NULL DEFAULT 0', 'SELECT 1')
  FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'sys_config' AND column_name = 'duration_days');
PREPARE p1_stmt FROM @p1_sql; EXECUTE p1_stmt; DEALLOCATE PREPARE p1_stmt;
SET @p1_sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `sys_config` ADD COLUMN `next_codes` VARCHAR(1000) NULL', 'SELECT 1')
  FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'sys_config' AND column_name = 'next_codes');
PREPARE p1_stmt FROM @p1_sql; EXECUTE p1_stmt; DEALLOCATE PREPARE p1_stmt;
SET @p1_sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `sys_config` ADD COLUMN `active_stage_sort_order` INT GENERATED ALWAYS AS (CASE WHEN config_type = ''SALES_STAGE'' AND deleted = 0 THEN sort_order ELSE NULL END) VIRTUAL', 'SELECT 1')
  FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'sys_config' AND column_name = 'active_stage_sort_order');
PREPARE p1_stmt FROM @p1_sql; EXECUTE p1_stmt; DEALLOCATE PREPARE p1_stmt;

SET @p1_sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `crm_product` ADD COLUMN `product_no` VARCHAR(32) NULL', 'SELECT 1')
  FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'crm_product' AND column_name = 'product_no');
PREPARE p1_stmt FROM @p1_sql; EXECUTE p1_stmt; DEALLOCATE PREPARE p1_stmt;
SET @p1_sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `crm_product` ADD COLUMN `description` TEXT NULL', 'SELECT 1')
  FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'crm_product' AND column_name = 'description');
PREPARE p1_stmt FROM @p1_sql; EXECUTE p1_stmt; DEALLOCATE PREPARE p1_stmt;
SET @p1_sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `crm_product` ADD COLUMN `unit` VARCHAR(32) NULL', 'SELECT 1')
  FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'crm_product' AND column_name = 'unit');
PREPARE p1_stmt FROM @p1_sql; EXECUTE p1_stmt; DEALLOCATE PREPARE p1_stmt;
SET @p1_sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `crm_product` ADD COLUMN `active_product_no` VARCHAR(32) GENERATED ALWAYS AS (CASE WHEN deleted = 0 AND product_no IS NOT NULL AND TRIM(product_no) <> '''' THEN TRIM(product_no) ELSE NULL END) VIRTUAL', 'SELECT 1')
  FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'crm_product' AND column_name = 'active_product_no');
PREPARE p1_stmt FROM @p1_sql; EXECUTE p1_stmt; DEALLOCATE PREPARE p1_stmt;
SET @p1_sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `crm_product` ADD COLUMN `active_name` VARCHAR(200) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN TRIM(name) ELSE NULL END) VIRTUAL', 'SELECT 1')
  FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'crm_product' AND column_name = 'active_name');
PREPARE p1_stmt FROM @p1_sql; EXECUTE p1_stmt; DEALLOCATE PREPARE p1_stmt;

UPDATE crm_product SET product_no = CONCAT('PRD', LPAD(id, 6, '0'))
WHERE product_no IS NULL OR TRIM(product_no) = '';

SET @p1_sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `sys_config` ADD UNIQUE KEY `uk_stage_active_sort` (`tenant_id`, `config_type`, `active_stage_sort_order`)', 'SELECT 1')
  FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'sys_config' AND index_name = 'uk_stage_active_sort');
PREPARE p1_stmt FROM @p1_sql; EXECUTE p1_stmt; DEALLOCATE PREPARE p1_stmt;
SET @p1_sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `crm_product` ADD UNIQUE KEY `uk_product_active_no` (`tenant_id`, `active_product_no`)', 'SELECT 1')
  FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'crm_product' AND index_name = 'uk_product_active_no');
PREPARE p1_stmt FROM @p1_sql; EXECUTE p1_stmt; DEALLOCATE PREPARE p1_stmt;
SET @p1_sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `crm_product` ADD UNIQUE KEY `uk_product_active_name` (`tenant_id`, `active_name`)', 'SELECT 1')
  FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'crm_product' AND index_name = 'uk_product_active_name');
PREPARE p1_stmt FROM @p1_sql; EXECUTE p1_stmt; DEALLOCATE PREPARE p1_stmt;

CREATE TABLE IF NOT EXISTS crm_product_category (
  id BIGINT PRIMARY KEY AUTO_INCREMENT, tenant_id BIGINT NOT NULL DEFAULT 1, name VARCHAR(100) NOT NULL,
  status TINYINT NOT NULL DEFAULT 1, sort_order INT NOT NULL DEFAULT 0, remark VARCHAR(500),
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  active_name VARCHAR(100) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN TRIM(name) ELSE NULL END) VIRTUAL,
  UNIQUE KEY uk_product_category_active_name (tenant_id, active_name), KEY idx_product_category_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='产品分类';

CREATE TABLE IF NOT EXISTS crm_manufacturer (
  id BIGINT PRIMARY KEY AUTO_INCREMENT, tenant_id BIGINT NOT NULL DEFAULT 1, code VARCHAR(32), name VARCHAR(200) NOT NULL,
  contact_name VARCHAR(100), contact_phone VARCHAR(40), status TINYINT NOT NULL DEFAULT 1, remark VARCHAR(500),
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  active_code VARCHAR(32) GENERATED ALWAYS AS (CASE WHEN deleted = 0 AND code IS NOT NULL AND TRIM(code) <> '' THEN TRIM(code) ELSE NULL END) VIRTUAL,
  active_name VARCHAR(200) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN TRIM(name) ELSE NULL END) VIRTUAL,
  UNIQUE KEY uk_manufacturer_active_code (tenant_id, active_code), UNIQUE KEY uk_manufacturer_active_name (tenant_id, active_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='厂家';

CREATE TABLE IF NOT EXISTS crm_opportunity_type (
  id BIGINT PRIMARY KEY AUTO_INCREMENT, tenant_id BIGINT NOT NULL DEFAULT 1, code VARCHAR(32), name VARCHAR(100) NOT NULL,
  status TINYINT NOT NULL DEFAULT 1, sort_order INT NOT NULL DEFAULT 0, remark VARCHAR(500),
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  active_code VARCHAR(32) GENERATED ALWAYS AS (CASE WHEN deleted = 0 AND code IS NOT NULL AND TRIM(code) <> '' THEN TRIM(code) ELSE NULL END) VIRTUAL,
  active_name VARCHAR(100) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN TRIM(name) ELSE NULL END) VIRTUAL,
  UNIQUE KEY uk_opportunity_type_active_code (tenant_id, active_code), UNIQUE KEY uk_opportunity_type_active_name (tenant_id, active_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商机类型';

CREATE TABLE IF NOT EXISTS crm_manufacturer_opportunity_type (
  id BIGINT PRIMARY KEY AUTO_INCREMENT, tenant_id BIGINT NOT NULL DEFAULT 1, manufacturer_id BIGINT NOT NULL, type_id BIGINT NOT NULL,
  enabled TINYINT NOT NULL DEFAULT 1,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  UNIQUE KEY uk_manufacturer_type (manufacturer_id, type_id), KEY idx_manufacturer_type_id (type_id),
  KEY idx_manufacturer_type_enabled (manufacturer_id, enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='厂家商机类型绑定';

CREATE TABLE IF NOT EXISTS crm_expense_type (
  id BIGINT PRIMARY KEY AUTO_INCREMENT, tenant_id BIGINT NOT NULL DEFAULT 1, code VARCHAR(32), name VARCHAR(100) NOT NULL,
  direction VARCHAR(16) NOT NULL, status TINYINT NOT NULL DEFAULT 1, sort_order INT NOT NULL DEFAULT 0, remark VARCHAR(500),
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  active_code VARCHAR(32) GENERATED ALWAYS AS (CASE WHEN deleted = 0 AND code IS NOT NULL AND TRIM(code) <> '' THEN TRIM(code) ELSE NULL END) VIRTUAL,
  active_name VARCHAR(100) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN TRIM(name) ELSE NULL END) VIRTUAL,
  UNIQUE KEY uk_expense_type_active_code (tenant_id, active_code),
  UNIQUE KEY uk_expense_type_active_name (tenant_id, direction, active_name), KEY idx_expense_type_direction (direction, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='费用类型';

INSERT INTO sys_menu (tenant_id, code, name, path, parent_id, sort_order)
SELECT 1, 'basedata:view', '基础信息配置', '/base-data', 0, 9
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE tenant_id = 1 AND code = 'basedata:view');

INSERT INTO sys_menu (tenant_id, code, name, path, parent_id, sort_order)
SELECT 1, 'basedata:edit', '基础信息编辑', NULL, parent.id, 1
FROM sys_menu parent
WHERE parent.tenant_id = 1 AND parent.code = 'basedata:view' AND parent.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE tenant_id = 1 AND code = 'basedata:edit');

INSERT INTO sys_role_menu (tenant_id, role_id, menu_id)
SELECT role.tenant_id, role.id, menu.id
FROM sys_role role JOIN sys_menu menu ON menu.tenant_id = role.tenant_id
WHERE role.code = 'ADMIN' AND role.deleted = 0 AND menu.deleted = 0
  AND menu.code IN ('basedata:view', 'basedata:edit')
ON DUPLICATE KEY UPDATE deleted = 0;

INSERT INTO crm_product_category (tenant_id, name, status, sort_order, remark)
SELECT 1, '服务', 1, 1, '默认服务分类'
WHERE NOT EXISTS (SELECT 1 FROM crm_product_category WHERE tenant_id = 1 AND name = '服务' AND deleted = 0);

INSERT INTO crm_product_category (tenant_id, name, status, sort_order, remark)
SELECT product.tenant_id, product.name, 1, 0, '历史产品分类'
FROM (
  SELECT DISTINCT tenant_id, TRIM(category) name FROM crm_product
  WHERE deleted = 0 AND category IS NOT NULL AND TRIM(category) <> ''
) product
WHERE NOT EXISTS (
  SELECT 1 FROM crm_product_category category
  WHERE category.tenant_id = product.tenant_id AND category.name = product.name AND category.deleted = 0
);

UPDATE crm_product SET category = '服务' WHERE category IS NULL OR TRIM(category) = '';

INSERT INTO crm_expense_type (tenant_id, code, name, direction, status, sort_order, remark)
SELECT 1, seed.code, seed.name, seed.direction, 1, seed.sort_order, seed.remark
FROM (
  SELECT 'EXP000001' code, '销售收入' name, 'INCOME' direction, 1 sort_order, '默认收入类型' remark
  UNION ALL SELECT 'EXP000002', '其他收入', 'INCOME', 2, '默认收入类型'
  UNION ALL SELECT 'EXP000003', '采购支出', 'EXPENSE', 1, '默认支出类型'
  UNION ALL SELECT 'EXP000004', '差旅支出', 'EXPENSE', 2, '默认支出类型'
) seed
WHERE NOT EXISTS (
  SELECT 1 FROM crm_expense_type item
  WHERE item.tenant_id = 1 AND item.deleted = 0
    AND (item.code = seed.code OR (item.name = seed.name AND item.direction = seed.direction))
);
