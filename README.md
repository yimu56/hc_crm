# HC CRM

面向公司内部使用的客户关系管理系统，覆盖「线索 → 客户 → 商机 → 合同 → 回款」完整流程，提供 REST API、RBAC、AI Skills、MCP Server 与 Webhook。

## 技术版本

| 组件 | 版本 | 说明 |
|---|---|---|
| Java | 17 | 后端运行时 |
| Spring Boot | 3.3.5 | 支持 Java 17 的稳定版本 |
| MyBatis-Plus | 3.5.7 | 使用 Spring Boot 3 专用启动器 |
| MySQL Connector/J | 8.3.0 | MySQL 8.0 数据库连接 |
| JJWT | 0.12.6 | JWT 签发与校验 |
| Apache POI | 5.3.0 | Excel 导入导出 |
| Node.js | 20.19.0 | 前端构建运行时 |
| Vue | 3.5.13 | 前端框架 |
| Vite | 6.0.5 | 前端构建工具 |
| TypeScript | 5.7.2 | 静态类型检查 |
| Element Plus | 2.9.1 | 管理界面组件 |
| Redis | 7.x | JWT 会话与注销状态 |

## 项目结构与包职责

```text
hc-crm/
├── pom.xml                         # Maven 单模块依赖与构建配置
├── schema.sql                      # 全量非破坏性 DDL
├── data.sql                        # 角色、菜单、阶段、审批流等基础数据
├── migration/                      # 已有环境的一次性增量迁移脚本
├── start.sh                        # jar 启动、日志与健康检查
├── nginx.conf                      # 静态托管与反向代理
├── src/
│   ├── main/java/com/hc/crm/
│   │   ├── common/                 # 统一响应、异常处理、公共实体字段
│   │   ├── config/                 # MVC、MyBatis、JWT 拦截与应用配置
│   │   ├── security/               # 登录上下文、JWT、RBAC 与数据范围
│   │   ├── domain/                 # MyBatis-Plus 业务实体
│   │   ├── repository/             # Mapper 接口与复杂统计查询
│   │   ├── service/                # 业务服务接口
│   │   ├── service/impl/           # 事务、审批、预测、统计等实现
│   │   ├── controller/             # REST API 控制器
│   │   └── mcp/                    # MCP Streamable HTTP 与工具定义
│   ├── main/resources/
│   │   ├── application.yml         # 本地环境配置，已加入忽略规则
│   │   ├── application-example.yml # 不含真实凭据的配置模板
│   │   └── mapper/                 # 复杂统计 XML
│   └── test/                       # 关键业务与安全单元测试
└── frontend/
    ├── package.json                # 前端固定版本依赖
    ├── vite.config.ts              # 开发代理与生产构建
    └── src/
        ├── api/                    # Axios 与统一响应处理
        ├── layout/                 # 管理后台布局
        ├── router/                 # 路由与登录守卫
        └── views/                  # 概览、线索、客户、商机、合同、回款
```

## 数据库初始化

目标数据库为 MySQL 8.0，默认库名为 `hc_crm`。执行前确认账号具备该库的 `CREATE、ALTER、INDEX、SELECT、INSERT、UPDATE、DELETE` 权限。

```bash
mysql -h MYSQL_HOST -u CRM_DB_USER -p < schema.sql
mysql -h MYSQL_HOST -u CRM_DB_USER -p < data.sql
```

`schema.sql` 使用 `CREATE TABLE IF NOT EXISTS`，不包含 `DROP TABLE`。已有同名表仍需先执行结构比对：

```sql
SELECT table_name, table_comment
FROM information_schema.tables
WHERE table_schema = 'hc_crm';

SHOW CREATE TABLE hc_crm.crm_lead;
```

如表结构不一致，先备份再执行 `migration/` 目录下的增量迁移，不直接覆盖生产数据。`migration/` 现有两项：`20261129_p1_lead_unique.sql`（有效线索公司名/电话唯一索引）与 `20261129_p2_team_scope.sql`（`sys_user.parent_id` 团队数据范围）。`data.sql` 使用 `INSERT IGNORE`，可重复执行。

## 配置

复制配置模板并填写环境参数：

```bash
cp src/main/resources/application-example.yml src/main/resources/application.yml
```

必须修改的项目：

- `spring.datasource`：MySQL 地址、账号和密码。
- `spring.data.redis`：目标机器本地 Redis。
- `crm.jwt.secret`：至少 32 字节的随机密钥，也可通过 `CRM_JWT_SECRET` 注入。
- `crm.mcp.token`：独立随机令牌，也可通过 `CRM_MCP_TOKEN` 注入。
- `crm.mcp.enabled-tools`：允许暴露的工具列表。
- `crm.upload-dir`：合同附件保存目录。

真实 `application.yml` 已加入 `.gitignore`，不应进入版本库或公开附件。

## 构建与测试

### 后端

```bash
mvn clean test
mvn clean package
java -jar target/hc-crm.jar
```

单元测试覆盖线索转化与查重、归属越权防护、商机赢率保留、回款超额与结清、系统只读端点权限、审批流程与 JWT。

### 前端

```bash
cd frontend
npm ci
npm run build
```

构建产物位于 `frontend/dist`，开发服务默认端口为 `5173`，后端默认端口为 `8080`。

## Linux 部署

### 一键安装（推荐）

项目根目录提供 `install.sh`，支持交互式一键部署：本机装 MySQL 或复用已有实例、自动建库建表、部署 jar 与前端、配置 nginx 与 systemd 开机自启、自定义企业名称。

```bash
sudo ./install.sh                      # 全交互
sudo ./install.sh --company="某科技有限公司" --db-pass=业务账号密码 --non-interactive   # 参数化
```

脚本目录需自带预编译产物 `hc-crm.jar` 与 `frontend/dist`。脚本幂等可重复执行；本机安装 MySQL 时会自动生成随机 root 密码并保存到 `mysql_root_password.txt`（权限 600）。

### 手动部署

Ubuntu/Debian 前置组件安装命令：

```bash
sudo apt update
sudo apt install -y openjdk-17-jre-headless nginx redis-server
sudo systemctl enable --now redis-server nginx
java -version
nginx -v
redis-cli ping
```

部署目录约定：

```text
/opt/hc-crm/
├── hc-crm.jar
├── application.yml
├── start.sh
├── frontend/
├── logs/
└── uploads/
```

启动与检查：

```bash
export CRM_JWT_SECRET=$(openssl rand -hex 32)
export CRM_MCP_TOKEN=$(openssl rand -hex 24)
chmod +x /opt/hc-crm/start.sh
/opt/hc-crm/start.sh
curl http://127.0.0.1:8080/api/health
```

`start.sh` 会拒绝空值或过短的 JWT/MCP 凭据。生产环境应通过受控的密钥配置方式注入环境变量，并妥善保存 MCP 令牌。

nginx 配置：

```bash
sudo cp nginx.conf /etc/nginx/conf.d/hc-crm.conf
sudo nginx -t
sudo systemctl reload nginx
```

## 默认账号

- 用户名：`admin`
- 密码：`admin123`
- 角色：管理员
- 数据范围：全部数据

首次登录后应创建独立管理账号并停用默认账号，同时更换 JWT 与 MCP 默认令牌。登录后可在右上角用户菜单中修改密码；管理员可在「用户管理」页面新增用户、编辑用户与分配角色。

## REST API 示例

统一响应结构：`{ "code": 0, "message": "成功", "data": {}, "timestamp": 0 }`。

登录：

```bash
TOKEN=$(curl -s http://127.0.0.1:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123"}' | python3 -c 'import json,sys; print(json.load(sys.stdin)["data"]["token"])')
```

创建线索：

```bash
curl http://127.0.0.1:8080/api/leads \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"companyName":"示例科技有限公司","contactName":"张联系人","phone":"13800000000","sourceChannel":"WEBSITE","productInterest":"标准咨询服务","intentionLevel":"HIGH"}'
```

主要端点：

| 领域 | 端点示例 |
|---|---|
| 线索查重 | `GET /api/leads/duplicates?companyName=示例公司&phone=13800000000` |
| 线索导入 | `POST /api/leads/import`，表单字段 `file` |
| 线索转化 | `POST /api/leads/{id}/convert` |
| 客户 360 | `GET /api/customers/{id}/360` |
| 商机阶段 | `PUT /api/opportunities/{id}/stage` |
| 模板报价 | `POST /api/contracts/quotes/{opportunityId}` |
| 合同审批 | `POST /api/contracts/{id}/approval` |
| 审批处理 | `POST /api/approvals/{instanceId}/action` |
| 回款计划 | `POST /api/payments/plans` |
| 实际到账 | `POST /api/payments/records` |
| 数据概览 | `GET /api/dashboard?period=MONTH&date=2026-01-01` |
| 元数据配置 | `GET/POST /api/system/configs` |
| 修改密码 | `POST /api/auth/change-password` |
| 用户管理 | `GET /api/system/users/full`、`POST /api/system/users` |
| Webhook | `GET/POST /api/webhooks` |

## MCP 接入

端点：`POST /mcp`，协议为 MCP Streamable HTTP，JSON-RPC 版本为 2.0，协议版本为 `2025-03-26`。支持 `initialize`、`ping`、`tools/list`、`tools/call` 和 SSE `GET /mcp`。

鉴权方式二选一：

- `Authorization: Bearer <MCP_TOKEN>`
- `X-MCP-Token: <MCP_TOKEN>`

初始化：

```bash
curl http://127.0.0.1:8080/mcp \
  -H "Authorization: Bearer $CRM_MCP_TOKEN" \
  -H 'Content-Type: application/json' \
  -H 'Accept: application/json, text/event-stream' \
  -d '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-03-26","capabilities":{},"clientInfo":{"name":"internal-agent","version":"1.0"}}}'
```

查询工具：

```bash
curl http://127.0.0.1:8080/mcp \
  -H "Authorization: Bearer $CRM_MCP_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}'
```

调用销售统计：

```bash
curl http://127.0.0.1:8080/mcp \
  -H "Authorization: Bearer $CRM_MCP_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"sales_statistics","arguments":{"period":"MONTH"}}}'
```

内置工具：`create_lead`、`query_customers`、`update_opportunity_stage`、`create_follow`、`sales_statistics`。未列入 `enabled-tools` 的工具不会出现在工具列表中，也无法调用。

## AI Skills

Skills 使用当前 JWT 调用本系统 REST API，保留 RBAC 与数据权限：

- `POST /api/skills/natural-lead`：自然语言创建线索。
- `POST /api/skills/duplicate-check`：公司名、电话智能查重。
- `POST /api/skills/natural-follow`：自然语言创建跟进记录。
- `GET /api/skills/follow-summary?bizType=CUSTOMER&bizId=1`：跟进摘要。
- `GET /api/skills/customer-summary/1`：客户 360 文本汇总。

自然语言示例：

```json
{
  "text": "为示例科技有限公司创建线索，联系人张三，电话13800000000，意向产品标准咨询服务，高意向"
}
```

## Webhook

支持事件：

- `lead.converted`：线索转化完成。
- `opportunity.won`：商机赢单。
- `contract.effective`：合同审批通过并生效。
- `payment.received`：实际到账登记。

订阅字段 `events` 可填写逗号分隔事件名或 `*`。请求头包含 `X-CRM-Event`；配置 `secret` 后同时包含 `X-CRM-Signature: sha256=<HMAC_SHA256_HEX>`，签名原文为完整 JSON 请求体。投递在业务事务提交后异步执行，结果保存于 `crm_webhook_log`。

## 安全说明

- 登录密码使用 BCrypt，JWT 会话同时保存于 Redis，注销立即失效；支持登录后自助修改密码。
- 菜单权限通过 `@RequirePermission` 校验，数据权限支持 `ALL`、`SELF` 与 `TEAM`（团队，基于 `sys_user.parent_id` 组织上下级关系）。
- 所有主要业务表预留 `tenant_id`，当前版本不启用租户隔离。
- 销售阶段、字段选项、线索转化映射和审批节点均通过配置表管理。
- MCP 与 REST 使用独立凭据，Webhook 使用独立订阅密钥。

## 许可证

项目采用 MIT License，版权署名为 `yimu56`，完整条款见 `LICENSE`。
