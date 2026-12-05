-- 基础配置数据；使用 INSERT IGNORE 支持重复执行。
USE hc_crm;
INSERT IGNORE INTO sys_user (id, tenant_id, username, password, nickname, status) VALUES
(1, 1, 'admin', '$2a$10$4lqXVP3P.J9fFdSiq.c3gemsJEUnvJ7xSV/nFXIfg22zF60xfsxzC', '系统管理员', 1);
INSERT IGNORE INTO sys_role (id, tenant_id, code, name, data_scope) VALUES
(1, 1, 'ADMIN', '管理员', 'ALL'), (2, 1, 'SALES', '销售人员', 'SELF');
INSERT IGNORE INTO sys_user_role (id, tenant_id, user_id, role_id) VALUES (1, 1, 1, 1);
INSERT IGNORE INTO sys_menu (id, tenant_id, code, name, path, parent_id, sort_order) VALUES
(1,1,'dashboard:view','数据概览','/dashboard',0,1),
(2,1,'lead:view','线索查看','/leads',0,2),(3,1,'lead:edit','线索编辑',NULL,2,1),(4,1,'lead:convert','线索转化',NULL,2,2),
(5,1,'customer:view','客户查看','/customers',0,3),(6,1,'customer:edit','客户编辑',NULL,5,1),
(7,1,'opportunity:view','商机查看','/opportunities',0,4),(8,1,'opportunity:edit','商机编辑',NULL,7,1),
(9,1,'contract:view','合同查看','/contracts',0,5),(10,1,'contract:edit','合同编辑',NULL,9,1),(11,1,'contract:approve','合同审批',NULL,9,2),
(12,1,'payment:view','回款查看','/payments',0,6),(13,1,'payment:edit','回款编辑',NULL,12,1),
(14,1,'product:view','产品查看','/products',0,7),(15,1,'product:edit','产品编辑',NULL,14,1),
(16,1,'system:manage','系统管理',NULL,0,8),
(17,1,'basedata:view','基础信息配置','/base-data',0,9),(18,1,'basedata:edit','基础信息编辑',NULL,17,1);
INSERT IGNORE INTO sys_role_menu (tenant_id, role_id, menu_id) SELECT 1,1,id FROM sys_menu WHERE tenant_id=1;
INSERT IGNORE INTO sys_config (tenant_id, config_type, config_key, config_value, extra, sort_order) VALUES
(1,'SALES_STAGE','DISCOVERY','需求发现','10',1),(1,'SALES_STAGE','QUALIFIED','方案确认','30',2),
(1,'SALES_STAGE','PROPOSAL','报价评估','50',3),(1,'SALES_STAGE','NEGOTIATION','商务谈判','75',4),
(1,'SALES_STAGE','WON','赢单','100',5),(1,'SALES_STAGE','LOST','输单','0',6),
(1,'INTENTION_LEVEL','HIGH','高',NULL,1),(1,'INTENTION_LEVEL','MEDIUM','中',NULL,2),(1,'INTENTION_LEVEL','LOW','低',NULL,3),
(1,'LEAD_STATUS','NEW','待跟进',NULL,1),(1,'LEAD_STATUS','FOLLOWING','跟进中',NULL,2),(1,'LEAD_STATUS','CONVERTED','已转化',NULL,3),(1,'LEAD_STATUS','INVALID','无效',NULL,4),
(1,'SOURCE_CHANNEL','WEBSITE','官网',NULL,1),(1,'SOURCE_CHANNEL','REFERRAL','转介绍',NULL,2),(1,'SOURCE_CHANNEL','PHONE','电话开发',NULL,3),(1,'SOURCE_CHANNEL','OTHER','其他',NULL,4),
(1,'CUSTOMER_LEVEL','A','A级',NULL,1),(1,'CUSTOMER_LEVEL','B','B级',NULL,2),(1,'CUSTOMER_LEVEL','C','C级',NULL,3),
(1,'DECISION_LEVEL','DECISION_MAKER','决策人',NULL,1),(1,'DECISION_LEVEL','INFLUENCER','影响人',NULL,2),(1,'DECISION_LEVEL','USER','使用人',NULL,3),
(1,'QUOTE_TEMPLATE','DEFAULT','默认报价模板','企业内部报价单',1);
INSERT IGNORE INTO crm_lead_field_mapping (tenant_id, source_field, target_field) VALUES
(1,'companyName','companyName'),(1,'contactName','name'),(1,'phone','phone'),(1,'email','email'),
(1,'sourceChannel','source'),(1,'productInterest','opportunityName'),(1,'ownerId','ownerId');
INSERT IGNORE INTO crm_approval_flow (id, tenant_id, biz_type, name, enabled) VALUES (1,1,'CONTRACT','合同默认审批流',1),(2,1,'QUOTE','报价默认审批流',1),(3,1,'DISCOUNT','折扣默认审批流',1);
INSERT IGNORE INTO crm_approval_node (tenant_id, flow_id, node_order, node_name, approver_id) VALUES (1,1,1,'管理员审批',1),(1,2,1,'管理员审批',1),(1,3,1,'管理员审批',1);
INSERT IGNORE INTO crm_product_category (id, tenant_id, name, status, sort_order, remark) VALUES
(1,1,'服务',1,1,'默认服务分类');
INSERT IGNORE INTO crm_product (id, tenant_id, product_no, name, description, specification, unit, price, category, status) VALUES
(1,1,'PRD000001','标准咨询服务','标准咨询服务','人天','人天',1500.00,'服务',1);
INSERT IGNORE INTO crm_expense_type (tenant_id, code, name, direction, status, sort_order, remark) VALUES
(1,'EXP000001','销售收入','INCOME',1,1,'默认收入类型'),
(1,'EXP000002','其他收入','INCOME',1,2,'默认收入类型'),
(1,'EXP000003','采购支出','EXPENSE',1,1,'默认支出类型'),
(1,'EXP000004','差旅支出','EXPENSE',1,2,'默认支出类型');
