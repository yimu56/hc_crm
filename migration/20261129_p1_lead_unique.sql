-- 已有数据库的一次性迁移；执行前先备份并合并查询结果中的重复有效线索。
USE hc_crm;

SELECT tenant_id, TRIM(company_name) AS company_name, COUNT(*) AS duplicate_count
FROM crm_lead
WHERE deleted = 0
GROUP BY tenant_id, TRIM(company_name)
HAVING COUNT(*) > 1;

SELECT tenant_id, TRIM(phone) AS phone, COUNT(*) AS duplicate_count
FROM crm_lead
WHERE deleted = 0 AND phone IS NOT NULL AND TRIM(phone) <> ''
GROUP BY tenant_id, TRIM(phone)
HAVING COUNT(*) > 1;

ALTER TABLE crm_lead
  ADD COLUMN active_company_name VARCHAR(200) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN TRIM(company_name) ELSE NULL END) VIRTUAL,
  ADD COLUMN active_phone VARCHAR(40) GENERATED ALWAYS AS (CASE WHEN deleted = 0 AND phone IS NOT NULL AND TRIM(phone) <> '' THEN TRIM(phone) ELSE NULL END) VIRTUAL,
  ADD UNIQUE KEY uk_lead_active_company (tenant_id, active_company_name),
  ADD UNIQUE KEY uk_lead_active_phone (tenant_id, active_phone);
