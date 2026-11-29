# HC CRM 系统使用说明

> 本文档基于项目真实源码、配置、SQL 脚本与部署脚本撰写，所有路径、配置项、字段、API 端点均可回溯到代码。凡代码中未实现的能力，均已明确标注。

- 文档版本：v1.5.0
- 对应代码：`hc-crm` 1.5.0（`pom.xml`）
- 适用读者：运维、开发、业务用户

---

## 目录

- [第一章：项目概述](#第一章项目概述)
- [第二章：环境要求与准备](#第二章环境要求与准备)
- [第三章：从零部署](#第三章从零部署)
- [第四章：系统配置说明](#第四章系统配置说明)
- [第五章：技术架构与实现方式](#第五章技术架构与实现方式)
- [第六章：业务使用指南](#第六章业务使用指南)
- [第七章：API 与 MCP 参考](#第七章api-与-mcp-参考)
- [第八章：运维与故障排查](#第八章运维与故障排查)
- [第九章：附录](#第九章附录)

---

# 第一章：项目概述

## 1.1 项目定位与业务价值

HC CRM 是一套**面向公司内部使用、私有化部署**的客户关系管理系统，覆盖「线索 → 客户 → 商机 → 合同 → 回款」完整 L2C（Lead to Cash）销售闭环，并提供 REST API、RBAC 权限、AI Skills、MCP Server 与 Webhook 能力。

业务价值：
- **流程闭环**：从线索采集、跟进、转化，到商机推进、报价、合同审批、回款与开票，全流程在一个系统内完成。
- **数据可追溯**：线索转化、商机阶段变更、合同审批、回款到账均留有记录（`crm_lead_field_mapping`、`crm_opportunity_stage_history`、`crm_approval_task`、`crm_payment_record`）。
- **AI 可对接**：内置 MCP Server，可被 WorkBuddy 等支持 MCP 的智能体直接调用；同时提供自然语言建线索、智能查重等 Skills 接口。
- **可配置**：销售阶段、字段选项、线索转化映射、审批节点均通过配置表管理，无需改代码。

## 1.2 功能模块清单

| 模块 | 后端入口 | 前端页面 | 说明 |
|---|---|---|---|
| 认证 | `AuthController` | `LoginView.vue` | 登录、当前用户、注销 |
| 数据概览 | `DashboardController` | `DashboardView.vue` | 日/周/月/年指标 + 销售漏斗 |
| 线索 | `LeadController` | `LeadView.vue` | 建单、查重、跟进、转化、导入导出、批量分配 |
| 客户 | `CustomerController` | `CustomerView.vue` | 主档、联系人、协作人、360 视图 |
| 商机 | `OpportunityController` | `OpportunityView.vue` | 产品、竞争对手、阶段推进、阶段历史 |
| 合同 | `ContractController` | `ContractView.vue` | 合同、附件、报价生成、审批提交 |
| 审批 | `ApprovalController` | 合同页内嵌 | 审批流配置、待办、通过/驳回 |
| 回款 | `PaymentController` | `PaymentView.vue` | 回款计划、实际到账、发票抬头、开票记录 |
| 产品 | `ProductController` | 商机详情内引用 | 产品目录 CRUD |
| 跟进 | `FollowController` | 线索/客户内嵌 | 通用跟进（LEAD/CUSTOMER/OPPORTUNITY） |
| 系统管理 | `SystemController` | **无前端页面**（仅 API） | 用户、角色、菜单、元数据配置 |
| Webhook | `WebhookController` | **无前端页面**（仅 API） | 订阅管理与投递日志 |
| AI Skills | `AiController` | 线索页「智能查重」 | 自然语言建线索、建跟进、查重、跟进摘要、客户摘要 |
| MCP Server | `McpController` | — | Streamable HTTP 协议，5 个工具 |
| 健康检查 | `HealthController` | — | 数据库/Redis 探活 |

> 说明：**系统管理、Webhook、产品、审批流配置均无独立前端页面**，通过 REST API 操作（详见第七、八章）。

## 1.3 技术架构总览

后端为经典 MVC 分层，前端为 Vue 3 单页应用，nginx 托管静态资源并反代 API。

```mermaid
flowchart TB
  subgraph Client[客户端]
    B[浏览器 Vue3 SPA]
    A[智能体 / MCP 客户端]
    W[外部系统 Webhook 接收端]
  end
  subgraph Edge[接入层 nginx]
    N[静态资源 + 反向代理]
  end
  subgraph App[Spring Boot 应用]
    I[JwtInterceptor 鉴权/权限]
    C[Controller 层]
    S[Service 层 事务编排]
    M[Mapper 层 MyBatis-Plus]
    MCP[MCP Controller/Service]
    WH[Webhook Service 异步投递]
  end
  subgraph Data[数据层]
    DB[(MySQL 8.0/8.4 30 张表)]
    R[(Redis JWT 会话)]
  end
  B -->|HTTP /api| N --> I --> C --> S --> M --> DB
  A -->|HTTP /mcp| N --> MCP --> S
  S --> R
  S --> WH -->|HTTP POST| W
  C -.登录写 jti.-> R
```

**分层调用关系**：`Controller`（参数校验、权限注解、统一响应）→ `Service`（业务编排、事务、行锁）→ `Mapper`（MyBatis-Plus `BaseMapper` + 少量自定义 SQL）→ MySQL。鉴权在 `JwtInterceptor` 中统一完成；数据权限通过 `DataScopes` 在 Service 查询层注入。

## 1.4 系统边界与本期不包含的能力

基于代码实际实现，本期**不包含**以下能力（均为代码中未发现）：
- **多租户隔离**：所有表预留 `tenant_id` 且默认填 1，但查询未按租户过滤（`MybatisConfig` 仅自动填 `tenant_id=1`），当前版本不启用租户隔离。
- **修改密码接口**：`AuthController` 仅有 login/me/logout；`SystemController` 更新用户时会把 `password` 置 `null`。**代码中未发现修改密码的 API**，需人工通过数据库更新 BCrypt 哈希或另行开发。
- **用户删除 / 角色删除 / 菜单删除接口**：仅有新增与关联分配。
- **部门实体 / 矩阵汇报**：数据范围已支持 `ALL` / `SELF` / `TEAM`（`TEAM` 基于 `sys_user.parent_id` 上级-下属链），但无独立「部门」实体、无矩阵汇报。
- **审批转交、会签、或签、加签**：审批为单审批人串行节点。
- **系统管理、Webhook、产品、审批流配置的前端页面**：仅提供 API。
- **Docker 部署**：项目不使用 Docker。

---

# 第二章：环境要求与准备

## 2.1 软硬件最低要求

| 组件 | 版本要求 | 依据 |
|---|---|---|
| JDK | **17**（`start.sh` 强校验主版本必须为 17） | `pom.xml` `<release>17</release>`；`start.sh` 校验 `JAVA_VERSION != 17` 即退出 |
| Maven | 3.8+（构建期） | `pom.xml` |
| MySQL | **8.0 或 8.4 LTS**（`install.sh` 本机安装走发行版默认 8.4 LTS；本文远程目标库 `192.168.31.118:3306` 实测 8.0.12） | `mysql-connector-j 8.3.0`；`schema.sql` 使用 utf8mb4、`ON UPDATE CURRENT_TIMESTAMP` |
| Redis | 7.x（`spring-boot-starter-data-redis`） | `application.yml` |
| nginx | 任意稳定版（用于静态托管 + 反代） | `nginx.conf` |
| Node.js | **20.19.0**（前端构建期） | `README.md` |
| 内存 | 建议 ≥ 2GB（JVM 默认 `-Xms256m -Xmx512m`） | `start.sh` `JAVA_OPTS` |
| 磁盘 | 建议 ≥ 10GB（jar 约 60MB + 日志 + 上传附件） | — |

## 2.2 目标机器环境检查与安装（Ubuntu/Debian）

```bash
# 检查
java -version        # 期望 openjdk version "17.x"
mvn -v               # 构建机需要
mysql --version      # 期望 8.0+
redis-cli ping       # 期望 PONG
nginx -v

# 安装（以 Ubuntu 22.04 为例）
sudo apt update
sudo apt install -y openjdk-17-jre-headless nginx redis-server mysql-client
sudo systemctl enable --now redis-server nginx
```

> 说明：若仅运行 jar，安装 `openjdk-17-jre-headless` 即可；构建机需额外安装 Maven 与 Node.js 20。

## 2.3 数据库账号权限要求与授权 SQL

应用账号需要目标库的建表与读写权限。以账号 `hc_crm` 为例：

```sql
-- 建议由 DBA 在 MySQL 上执行
CREATE USER IF NOT EXISTS 'hc_crm'@'%' IDENTIFIED BY '<your-db-password>';
CREATE DATABASE IF NOT EXISTS hc_crm DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
GRANT CREATE, ALTER, INDEX, SELECT, INSERT, UPDATE, DELETE ON hc_crm.* TO 'hc_crm'@'%';
FLUSH PRIVILEGES;
```

> 注意：`schema.sql` 首行包含 `CREATE DATABASE IF NOT EXISTS hc_crm`，若账号无建库权限，需先由 DBA 建库，并拥有该库的 `CREATE/ALTER/INDEX` 权限以创建表与索引。

## 2.4 网络与端口说明

| 端口 | 用途 | 来源 |
|---|---|---|
| `80` | nginx 对外（前端 + API 反代） | `nginx.conf` `listen 80` |
| `8080` | 后端 Spring Boot | `application.yml` `server.port: 8080` |
| `3306` | MySQL（IPv4/IPv6 视部署） | 数据源连接串 |
| `6379` | Redis（默认本机） | `application.yml` |
| `5173` | 前端开发服务器（仅开发） | `vite.config.ts` |

MCP 复用 nginx 80 端口的 `/mcp` 路径（`nginx.conf` 中 `location = /mcp` 反代到 `127.0.0.1:8080`）。

---

# 第三章：从零部署

> 以下步骤以「应用目录 `/opt/hc-crm`」为约定（`README.md`、`start.sh` 约定）。实际某次部署中观察到目录为 `/home/linux/hc-crm`，二者流程完全一致，只需替换路径。

## 3.0 一键安装（推荐）

项目根目录提供 `install.sh`，可交互式完成全量部署，覆盖下述 3.1~3.8 的手工步骤：

```bash
# 全交互（询问 MySQL 本机安装/复用远程、企业名称、业务账号密码等）
sudo ./install.sh

# 参数化（跳过交互）
sudo ./install.sh --mysql-host=192.168.31.118 --mysql-root-user=root \
    --mysql-root-pass=xxx --db-pass=业务账号密码 --company="某科技有限公司" --non-interactive
```

关键行为：
- **组件**：自动安装 `openjdk-17-jre-headless`、`nginx`、`redis-server`；MySQL 按需「本机安装（发行版默认 8.4 LTS）」或「复用已有实例」。
- **数据库**：建库、导入 `schema.sql` / `data.sql` / `migration/*.sql`、创建并授权业务账号 `hc_crm`；已有库先 `mysqldump` 备份到脚本目录 `backup/`。
- **本机 MySQL**：自动生成随机 root 密码，写入 `mysql_root_password.txt`（权限 600）并回显。
- **企业名称**：替换前端品牌名 `HC CRM`（`--company` 指定）。
- **幂等**：组件、库表、索引、密钥、配置均检测后跳过，可安全重复执行。
- **开机自启**：自动生成 `hc-crm.service` 并启用 nginx / redis / 后端自启。
- **产物约定**：脚本同目录需自带预编译产物 `hc-crm.jar` 与 `frontend/dist`。

> 若仍需手工逐步部署（如已有精细化运维规范），继续看 3.1~3.8。

## 3.1 步骤 1：上传项目代码

```bash
# 方式一：git
sudo mkdir -p /opt/hc-crm && cd /opt/hc-crm
sudo git clone <your-repo-url> .

# 方式二：scp 上传整个 hc-crm 目录
scp -r ./hc-crm/* linux@<server-ip>:/opt/hc-crm/
```

项目根目录应包含：`pom.xml`、`schema.sql`、`data.sql`、`start.sh`、`nginx.conf`、`src/`、`frontend/`。

## 3.2 步骤 2：初始化数据库

```bash
# 1) 建库（目标环境：192.168.31.118:3306；若账号无建库权限先由 DBA 建库）
mysql -h 192.168.31.118 -P 3306 -u hc_crm -p < schema.sql

# 2) 灌入种子数据（角色、菜单、销售阶段、审批流、默认账号、示例产品）
mysql -h 192.168.31.118 -P 3306 -u hc_crm -p hc_crm < data.sql
```

注意事项：
- `schema.sql` 使用 `CREATE DATABASE IF NOT EXISTS` + `CREATE TABLE IF NOT EXISTS`，**不包含 DROP**，可重复执行。
- 目标库若已有同名表，执行前应 `SHOW CREATE TABLE` 比对结构，差异部分单独写迁移语句，切勿覆盖生产数据。
- `data.sql` 使用 `INSERT IGNORE`，可重复执行。
- 字符集统一 `utf8mb4 / utf8mb4_unicode_ci`，否则 emoji 等字符会写入失败。
- **实测状态**：目标库 `hc_crm@192.168.31.118:3306`（MySQL 8.0.12）已按 `schema.sql` 初始化，`SHOW TABLES` 返回 **30 张表**，与 `schema.sql` 的 DDL 一致（已用 `DESC` 核对 `crm_lead`/`crm_opportunity`/`crm_contract`/`crm_payment_plan`/`sys_user` 等核心表）。全新环境仍需按上述两条脚本初始化；若目标库为空库，`/api/health` 会返回 503（连接可用但无表，业务调用报错）。

初始化后可用如下命令核对：

```sql
USE hc_crm;
SHOW TABLES;                          -- 期望 30 张表
SELECT username, nickname FROM sys_user;      -- 期望存在 admin
SELECT config_type, config_key, config_value FROM sys_config ORDER BY config_type, sort_order;
```

## 3.3 步骤 3：配置 application.yml

```bash
cp src/main/resources/application-example.yml src/main/resources/application.yml
vi src/main/resources/application.yml
```

配置项逐项说明见[第四章](#第四章系统配置说明)。**至少必须修改**：`spring.datasource.*`、`crm.jwt.secret`、`crm.mcp.token`。

> 实际部署中，`application.yml` 放在应用目录（如 `/opt/hc-crm/application.yml`），由 `start.sh` 通过 `--spring.config.location=file:$APP_DIR/application.yml` 加载，而非打包进 jar。

## 3.4 步骤 4：Maven 打包后端

```bash
cd /opt/hc-crm
mvn clean package -DskipTests        # 快速打包
# 或带单测
mvn clean test && mvn clean package
```

产物：`target/hc-crm.jar`（`pom.xml` `<finalName>hc-crm</finalName>`）。将其复制到运行目录：

```bash
cp target/hc-crm.jar /opt/hc-crm/hc-crm.jar
```

## 3.5 步骤 5：前端构建

```bash
cd /opt/hc-crm/frontend
npm ci          # 依据 package-lock.json 安装
npm run build   # 先 vue-tsc 类型检查，再 vite build
```

产物：`frontend/dist/`。将其作为 nginx 的 `root`：

```bash
mkdir -p /opt/hc-crm/frontend-dist
cp -r frontend/dist/* /opt/hc-crm/frontend-dist/
```

## 3.6 步骤 6：配置 nginx

真实配置（`nginx.conf`）与逐行解释：

```nginx
server {
    listen 80;                                  # 对外端口
    server_name crm.internal.example;           # 改为实际域名或 _
    root /opt/hc-crm/frontend;                  # 前端 dist 目录（见下方说明）
    index index.html;
    client_max_body_size 20m;                   # 与 spring.multipart.max-request-size 对齐

    gzip on;
    gzip_types text/plain text/css application/json application/javascript image/svg+xml;

    add_header X-Content-Type-Options nosniff always;
    add_header X-Frame-Options SAMEORIGIN always;
    add_header Referrer-Policy strict-origin-when-cross-origin always;

    location / {
        try_files $uri $uri/ /index.html;        # SPA history 路由回退
    }

    location /api/ {
        proxy_pass http://127.0.0.1:8080;        # 后端 API
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_connect_timeout 5s;
        proxy_read_timeout 60s;
    }

    location = /mcp {                            # MCP Streamable HTTP（SSE 长连接）
        proxy_pass http://127.0.0.1:8080;
        proxy_http_version 1.1;
        proxy_set_header Host $host;
        proxy_set_header Connection "";
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_buffering off;                     # 必须关闭缓冲，否则 SSE 不实时
        proxy_cache off;
        proxy_read_timeout 3600s;
    }

    location ~* \.(js|css|png|jpg|jpeg|gif|svg|woff2)$ {
        expires 7d;
        add_header Cache-Control "public, max-age=604800, immutable";
        try_files $uri =404;
    }
}
```

部署与生效：

```bash
sudo cp nginx.conf /etc/nginx/conf.d/hc-crm.conf
sudo nginx -t
sudo systemctl reload nginx
```

> `root` 路径：仓库自带的 `nginx.conf` 写的是 `/opt/hc-crm/frontend`，即把 `dist` 内容直接放在该目录（或把 `frontend` 替换为 `frontend-dist`）。请与实际放置目录保持一致。

## 3.7 步骤 7：启动后端

方式一（推荐，使用 `start.sh`）：先准备密钥文件 `runtime.env`（权限 600）：

```bash
cat > /opt/hc-crm/runtime.env <<'EOF'
CRM_JWT_SECRET=<32字节以上随机串，可用 openssl rand -hex 32 生成>
CRM_MCP_TOKEN=<24字节以上随机串，可用 openssl rand -hex 24 生成>
CRM_MCP_TOOLS=create_lead,query_customers,update_opportunity_stage,create_follow,sales_statistics
EOF
chmod 600 /opt/hc-crm/runtime.env
chmod +x /opt/hc-crm/start.sh
/opt/hc-crm/start.sh
```

`start.sh` 关键行为（真实代码）：
- 读取 `runtime.env` 注入环境变量；
- 校验 Java 主版本必须为 **17**；
- 强校验 `CRM_JWT_SECRET >= 32` 且 `CRM_MCP_TOKEN >= 24`，否则拒绝启动；
- 以 `nohup java $JAVA_OPTS -jar hc-crm.jar --spring.config.location=file:$APP_DIR/application.yml >> logs/hc-crm-console.log 2>&1 &` 后台启动，写 PID 到 `hc-crm.pid`；
- 循环 30 次、每次间隔 2 秒探测 `http://127.0.0.1:8080/api/health` 做健康检查。

默认 JVM 参数（`start.sh`）：
```
-Xms256m -Xmx512m -XX:+UseG1GC -XX:MaxGCPauseMillis=200 -Dfile.encoding=UTF-8 -Duser.timezone=Asia/Shanghai
```

方式二（手动）：

```bash
cd /opt/hc-crm
export CRM_JWT_SECRET=$(openssl rand -hex 32)
export CRM_MCP_TOKEN=$(openssl rand -hex 24)
nohup java -Xms256m -Xmx512m -XX:+UseG1GC -Dfile.encoding=UTF-8 -Duser.timezone=Asia/Shanghai \
  -jar hc-crm.jar --spring.config.location=file:/opt/hc-crm/application.yml \
  >> logs/hc-crm-console.log 2>&1 &
```

**开机自启（可选，systemd）**——项目未自带 unit，可自建：

```ini
# /etc/systemd/system/hc-crm.service
[Unit]
Description=HC CRM
After=network.target redis-server.service

[Service]
Type=simple
WorkingDirectory=/opt/hc-crm
EnvironmentFile=/opt/hc-crm/runtime.env
ExecStart=/usr/bin/java -Xms256m -Xmx512m -XX:+UseG1GC -Dfile.encoding=UTF-8 -Duser.timezone=Asia/Shanghai -jar /opt/hc-crm/hc-crm.jar --spring.config.location=file:/opt/hc-crm/application.yml
Restart=on-failure

[Install]
WantedBy=multi-user.target
```
```bash
sudo systemctl daemon-reload && sudo systemctl enable --now hc-crm
```

## 3.8 步骤 8：验证部署

```bash
# 1) 健康检查（不需要登录）
curl -s http://127.0.0.1:8080/api/health
# 期望: {"code":0,...,"data":{"database":"UP","redis":"UP","status":"UP"}}

# 2) 登录拿 token
TOKEN=$(curl -s http://127.0.0.1:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123"}' \
  | python3 -c 'import json,sys;print(json.load(sys.stdin)["data"]["token"])')

# 3) 带 token 访问业务接口
curl -s http://127.0.0.1:8080/api/dashboard?period=MONTH -H "Authorization: Bearer $TOKEN"

# 4) 浏览器访问 http://<server-ip>/ 出现登录页
```

## 3.9 步骤 9：常见问题与回滚

| 现象 | 排查方向 |
|---|---|
| 进程起不来 | 看 `logs/hc-crm-console.log`；常见为 Java 版本非 17、`CRM_JWT_SECRET`/`CRM_MCP_TOKEN` 为空或过短、数据源连不上 |
| 健康检查 `status=DEGRADED` | `database` 或 `redis` 为 DOWN，检查连接串/网络/Redis 服务 |
| 页面 404 | nginx `root` 指向错误，或未配置 `try_files ... /index.html` |
| 页面 502 | 后端未启动或端口非 8080，`proxy_pass` 与之不符 |
| 接口 401 | token 过期或被注销（Redis 中 `crm:token:<jti>` 不存在） |

**回滚**：保留上一版 `hc-crm.jar` 与 `frontend/dist`，替换后重启即可；数据库结构变更多为新增表/字段，回滚前先备份（见第八章）。

---

# 第四章：系统配置说明

## 4.1 application.yml 全部配置项

| 配置项 | 默认值 / 示例 | 含义 |
|---|---|---|
| `server.port` | `8080` | 后端 HTTP 端口 |
| `server.shutdown` | `graceful` | 优雅停机 |
| `spring.datasource.driver-class-name` | `com.mysql.cj.jdbc.Driver` | MySQL 驱动 |
| `spring.datasource.url` | `jdbc:mysql://<host>:<port>/hc_crm?...` | 数据源，含 `serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true` |
| `spring.datasource.username` | `hc_crm` | 数据库账号 |
| `spring.datasource.password` | `<your-db-password>` | 数据库密码（**不要明文入库/入仓**） |
| `spring.datasource.hikari.maximum-pool-size` | `20` | 连接池上限 |
| `spring.datasource.hikari.minimum-idle` | `2` | 最小空闲 |
| `spring.datasource.hikari.connection-timeout` | `5000` | 获取连接超时（ms） |
| `spring.data.redis.host` | `127.0.0.1` | Redis 地址 |
| `spring.data.redis.port` | `6379` | Redis 端口 |
| `spring.data.redis.timeout` | `3s` | Redis 超时 |
| `spring.servlet.multipart.max-file-size` | `20MB` | 单文件上限（与 nginx `client_max_body_size` 对齐） |
| `spring.servlet.multipart.max-request-size` | `20MB` | 单请求上限 |
| `spring.jackson.time-zone` | `Asia/Shanghai` | JSON 时区 |
| `spring.jackson.date-format` | `yyyy-MM-dd HH:mm:ss` | 日期序列化格式 |
| `mybatis-plus.mapper-locations` | `classpath:/mapper/*.xml` | 复杂 SQL 位置 |
| `mybatis-plus.configuration.map-underscore-to-camel-case` | `true` | 下划线转驼峰 |
| `mybatis-plus.configuration.log-impl` | `Slf4jImpl` | SQL 日志实现（需调日志级别才输出，见 8.3） |
| `mybatis-plus.global-config.db-config.id-type` | `auto` | 主键自增 |
| `mybatis-plus.global-config.db-config.logic-delete-field` | `deleted` | 逻辑删除字段 |
| `mybatis-plus.global-config.db-config.logic-delete-value` | `1` | 已删标记 |
| `mybatis-plus.global-config.db-config.logic-not-delete-value` | `0` | 未删标记 |
| `crm.jwt.secret` | `${CRM_JWT_SECRET}` | JWT 签名密钥，**≥32 字节**；`CrmProperties.validateSecrets()` 强校验 |
| `crm.jwt.expire-hours` | `12` | token 有效期（小时），同时决定 Redis jti 的 TTL |
| `crm.mcp.token` | `${CRM_MCP_TOKEN}` | MCP 访问令牌，**≥24 字节**，强校验 |
| `crm.mcp.enabled-tools` | `${CRM_MCP_TOOLS:create_lead,...}` | 允许暴露的 MCP 工具（逗号分隔） |
| `crm.upload-dir` | `${CRM_UPLOAD_DIR:./uploads}` | 合同附件保存目录 |
| `crm.webhook-timeout-ms` | `5000` | Webhook 投递超时（ms） |
| `logging.level.com.hc.crm` | `info` | 业务包日志级别 |
| `logging.file.name` | `logs/hc-crm.log` | 应用日志文件（相对路径，注意 CWD，见 8.2） |

## 4.2 业务配置（配置表驱动）

业务元数据存放在 `sys_config`，通过 `config_type` 分组：

| `config_type` | `config_key`（示例） | `config_value` | `extra` | 用途 |
|---|---|---|---|---|
| `SALES_STAGE` | `DISCOVERY` / `QUALIFIED` / `PROPOSAL` / `NEGOTIATION` / `WON` / `LOST` | 需求发现 / 方案确认 / 报价评估 / 商务谈判 / 赢单 / 输单 | 阶段概率（10/30/50/75/100/0） | 商机阶段与赢率基数 |
| `INTENTION_LEVEL` | `HIGH` / `MEDIUM` / `LOW` | 高 / 中 / 低 | — | 线索意向 |
| `LEAD_STATUS` | `NEW` / `FOLLOWING` / `CONVERTED` / `INVALID` | 待跟进 / 跟进中 / 已转化 / 无效 | — | 线索状态 |
| `SOURCE_CHANNEL` | `WEBSITE` / `REFERRAL` / `PHONE` / `OTHER` | 官网 / 转介绍 / 电话开发 / 其他 | — | 来源渠道 |
| `CUSTOMER_LEVEL` | `A` / `B` / `C` | A级 / B级 / C级 | — | 客户等级 |
| `DECISION_LEVEL` | `DECISION_MAKER` / `INFLUENCER` / `USER` | 决策人 / 影响人 / 使用人 | — | 联系人决策链 |
| `QUOTE_TEMPLATE` | `DEFAULT` | 默认报价模板 | 企业内部报价单 | 报价单模板标识 |

- **销售阶段**：`OpportunityServiceImpl.stage(code)` 读取 `extra` 作为阶段概率基数，用于赢率计算。
- **字段选项**：前端各页面下拉通过 `GET /api/system/configs?type=XXX` 动态渲染。
- **角色权限**：`sys_role`（`data_scope`：`ALL`/`SELF`）、`sys_menu`（权限码如 `lead:view`）、`sys_user_role`、`sys_role_menu` 四张表。种子数据仅给 `ADMIN` 角色分配全部 16 个菜单；**`SALES` 角色默认无菜单关联**，需通过 `POST /api/system/roles/{roleId}/menus/{menuId}` 逐项分配后，销售员才具备对应权限。
- **线索转化映射**：`crm_lead_field_mapping`（`source_field → target_field`），`LeadServiceImpl.convert()` 据此把线索字段写入客户/联系人/商机。

## 4.3 配置变更后的生效方式

| 变更类型 | 生效方式 |
|---|---|
| `application.yml`（端口、数据源、密钥等） | 重启后端进程 |
| `sys_config` 业务字典/阶段概率 | 即时生效（每次请求实时查表） |
| 角色/菜单/用户授权 | 即时生效于**新登录**；已登录会话的权限在下次请求时由 `loadUser` 重新加载，因此也会即时生效（`JwtInterceptor` 每次请求调用 `authService.loadUser`） |
| 审批流/节点 | 提交新审批时读取最新配置 |
| 前端页面 | 重新 `npm run build` 并替换 `dist` |

> 注意：`crm.jwt.secret` 变更会导致所有已签发 token 失效，需全员重新登录。

---

# 第五章：技术架构与实现方式

## 5.1 后端分层架构

| 层 | 包路径 | 职责 | 代表类 |
|---|---|---|---|
| 入口 | `com.hc.crm` | 启动、启用异步/定时 | `CrmApplication`（`@EnableAsync`、`@EnableScheduling`） |
| 鉴权 | `com.hc.crm.config` / `security` | JWT 校验、权限注解、数据范围 | `JwtInterceptor`、`RequirePermission`、`AuthContext`、`DataScopes`、`JwtService`、`LoginUser` |
| 控制器 | `com.hc.crm.controller` | 路由、`@Valid` 校验、统一响应 | `LeadController` 等 12 个 |
| 服务 | `com.hc.crm.service` / `service.impl` | 业务编排、`@Transactional`、行锁 | `LeadServiceImpl` 等 |
| 持久 | `com.hc.crm.repository` | MyBatis-Plus Mapper | `LeadMapper`、`DashboardMapper` 等 |
| 领域 | `com.hc.crm.domain` | 实体（继承 `BaseEntity`） | `Lead`、`Customer` 等 |
| 公共 | `com.hc.crm.common` | 统一响应、异常、基类 | `ApiResponse`、`BizException`、`GlobalExceptionHandler`、`BaseEntity` |
| AI | `com.hc.crm.mcp` | MCP 协议与工具 | `McpController`、`McpService` |

## 5.2 数据模型（核心实体关系）

```mermaid
erDiagram
  CRM_LEAD ||--o| CRM_CUSTOMER : "converted_customer_id"
  CRM_CUSTOMER ||--o{ CRM_CONTACT : "customer_id"
  CRM_CUSTOMER ||--o{ CRM_OPPORTUNITY : "customer_id"
  CRM_CUSTOMER ||--o{ CRM_CONTRACT : "customer_id"
  CRM_CUSTOMER ||--o{ CRM_CUSTOMER_COLLABORATOR : "customer_id"
  CRM_CUSTOMER ||--o{ CRM_INVOICE_TITLE : "customer_id"
  CRM_OPPORTUNITY ||--o{ CRM_OPPORTUNITY_PRODUCT : "opportunity_id"
  CRM_OPPORTUNITY ||--o{ CRM_OPPORTUNITY_COMPETITOR : "opportunity_id"
  CRM_OPPORTUNITY ||--o{ CRM_OPPORTUNITY_STAGE_HISTORY : "opportunity_id"
  CRM_OPPORTUNITY ||--o{ CRM_QUOTE : "opportunity_id"
  CRM_QUOTE ||--o{ CRM_QUOTE_ITEM : "quote_id"
  CRM_CONTRACT ||--o{ CRM_PAYMENT_PLAN : "contract_id"
  CRM_CONTRACT ||--o{ CRM_PAYMENT_RECORD : "contract_id"
  CRM_CONTRACT ||--o{ CRM_INVOICE_RECORD : "contract_id"
  CRM_PAYMENT_PLAN ||--o{ CRM_PAYMENT_RECORD : "plan_id"
  SYS_USER ||--o{ SYS_USER_ROLE : "user_id"
  SYS_ROLE ||--o{ SYS_USER_ROLE : "role_id"
  SYS_ROLE ||--o{ SYS_ROLE_MENU : "role_id"
  SYS_MENU ||--o{ SYS_ROLE_MENU : "menu_id"
  CRM_APPROVAL_FLOW ||--o{ CRM_APPROVAL_NODE : "flow_id"
  CRM_APPROVAL_FLOW ||--o{ CRM_APPROVAL_INSTANCE : "flow_id"
  CRM_APPROVAL_INSTANCE ||--o{ CRM_APPROVAL_TASK : "instance_id"
  CRM_WEBHOOK_SUBSCRIPTION ||--o{ CRM_WEBHOOK_LOG : "subscription_id"
  CRM_LEAD ||--o{ CRM_FOLLOW : "biz_id(LEAD)"
  CRM_CUSTOMER ||--o{ CRM_FOLLOW : "biz_id(CUSTOMER)"
  CRM_OPPORTUNITY ||--o{ CRM_FOLLOW : "biz_id(OPPORTUNITY)"
```

> 说明：数据库**未建立物理外键**，关联由应用层维护（`schema.sql` 中仅有普通索引）。这是 P1 级数据完整性风险的来源之一（删除父记录可能产生孤儿），运维时需注意。

### 核心表字段说明

**`crm_lead` 线索**（`Lead.java`）

| 字段 | 类型 | 说明 |
|---|---|---|
| `company_name` | varchar(200) | 公司名称（唯一必填） |
| `contact_name` / `phone` / `email` | varchar | 联系人、电话、邮箱 |
| `source_channel` | varchar(64) | 来源渠道（对应 `SOURCE_CHANNEL`） |
| `product_interest` | varchar(255) | 意向产品（转化时作为商机名主体） |
| `intention_level` | varchar(32) | 意向等级 |
| `follow_status` | varchar(32) | `NEW/FOLLOWING/CONVERTED/INVALID` |
| `owner_id` | bigint | 负责人 |
| `converted_customer_id` | bigint | 转化后客户 ID |

**`crm_opportunity` 商机**（`Opportunity.java`）：`name`、`customer_id`、`amount`、`stage_code`、`win_rate`（人工/阶段赢率）、`forecast_rate`（系统预测）、`expected_date`、`owner_id`、`status`（`OPEN/WON/LOST`）、`won_at`。

**`crm_contract` 合同**（`Contract.java`）：`contract_no`（租户内唯一）、`opportunity_id`、`customer_id`、`amount`、`sign_date`、`effective_date`、`expiry_date`、`status`（`DRAFT/APPROVING/EFFECTIVE/REJECTED`）、`attachment_url`（多附件以 `;` 拼接）、`owner_id`。

**`crm_payment_plan` 回款计划**：`contract_id`、`period_no`、`amount`、`received_amount`、`due_date`、`status`（`PENDING/PARTIAL/SETTLED/OVERDUE`）。

**`crm_payment_record` 实际到账**：`plan_id`、`contract_id`、`amount`、`paid_at`、`transaction_no`、`remark`。

**`crm_quote` / `crm_quote_item` 报价**：报价单 `quote_no`、`opportunity_id`、`customer_id`、`amount`、`status`、`content_html`（整页 HTML 报价单）；明细 `product_id`、`product_name`、`quantity`、`price`。

> 完整 30 张表的 DDL 见项目 `schema.sql`，此处不逐一罗列。

## 5.3 关键技术实现

### 5.3.1 线索转化（一操作生成客户/联系人/商机）

**文件**：`src/main/java/com/hc/crm/service/impl/LeadServiceImpl.java`
**方法**：`convert(Long id, Long ownerId)`，标注 `@Transactional`

```mermaid
sequenceDiagram
  participant C as LeadController
  participant S as LeadServiceImpl
  participant DB as MySQL
  C->>S: POST /api/leads/{id}/convert
  S->>DB: SELECT * FROM crm_lead WHERE id=? FOR UPDATE (lockById)
  S->>S: 校验归属 verifyOwner / 已转化拦截 / 同名客户拦截
  S->>DB: 读 crm_lead_field_mapping (enabled=1)
  S->>DB: INSERT crm_customer
  S->>DB: INSERT crm_contact (customer_id=customer.id)
  S->>DB: INSERT crm_opportunity (customer_id=customer.id, stage=DISCOVERY, winRate=10)
  S->>DB: UPDATE crm_lead SET follow_status=CONVERTED, converted_customer_id=?
  S-->>S: 事务提交后 publish("lead.converted")
  S-->>C: ConversionResult(customer, contact, opportunity)
```

要点：
- `leadMapper.lockById` 使用 `SELECT ... FOR UPDATE` 行锁（`LeadMapper.java`），防止并发生成重复客户；
- 三层幂等保护：已转化（`follow_status=CONVERTED` 或 `converted_customer_id!=null`）、同名客户已存在；
- 字段映射由 `applyMapping()` 依据 `crm_lead_field_mapping` 动态写入（如 `sourceChannel→customer.source`、`productInterest→opportunityName`）；
- 整个方法在一个事务内，任一步失败全部回滚；Webhook 投递在**事务提交后**异步触发（见 5.3.10）。

### 5.3.2 审批流引擎

**文件**：`src/main/java/com/hc/crm/service/impl/ApprovalServiceImpl.java`
**方法**：`submit(bizType, bizId)`、`approve(instanceId, approved, comment)`

- **配置**：`crm_approval_flow`（按 `biz_type` 启用）→ `crm_approval_node`（`flow_id` + `node_order` 串行，`approver_id` 指定审批人）。种子数据为 CONTRACT/QUOTE/DISCOUNT 各 1 个节点「管理员审批」（审批人 admin）。
- **状态存储**：`crm_approval_instance`（`status: PENDING/APPROVED/REJECTED`、`current_node`）与 `crm_approval_task`（每节点一条，`status: WAITING/PENDING/APPROVED/REJECTED`，含 `comment`、`approved_at`）。
- **流转逻辑**：`submit` 将业务状态置 `APPROVING` 并生成实例+任务；`approve` 通过后找下一个 `node_order`，无下一节点则业务状态置 `EFFECTIVE`（合同）并记录生效日期、触发 `contract.effective`；驳回则实例 `REJECTED`、业务回到 `DRAFT`。
- **并发控制**：`instanceMapper.lockById`、`taskMapper.lockByInstanceAndNode` 均 `FOR UPDATE`。
- **权限**：`@RequirePermission("contract:approve")`（处理）、`("contract:edit")`（提交）；处理人须为当前节点 `approver_id` 或 `isAdmin()`。

### 5.3.3 赢率预测算法

**文件**：`OpportunityServiceImpl.java`，方法 `changeStage` 与 `calculateForecast`

- 阶段概率基数 `base` 取自 `sys_config(SALES_STAGE).extra`（如 DISCOVERY=10、WON=100）。
- 阶段变更时：`winRate = base`；`forecastRate` 计算规则：
  - `WON → 100`，`LOST → 0`；
  - 其他：`base` + 活跃度得分（最近跟进 0–7 天 +10；>30 天 -10；无跟进按最久处理）+ 预计成交日已过期 -15 + 金额>0 +5，最终 `clamp(0, 95)`。
- 每次变更写入 `crm_opportunity_stage_history`（`from_stage/to_stage/changed_by/remark`），永久保留。

### 5.3.4 RBAC 权限体系（角色-菜单-数据三级）

| 层级 | 实现 | 位置 |
|---|---|---|
| 角色 | `sys_role.data_scope = ALL / SELF / TEAM` | `AuthServiceImpl.loadUser` 计算 `LoginUser.dataScope` |
| 菜单/接口权限 | `sys_menu.code`（如 `lead:view`）→ `@RequirePermission("lead:view")` 校验 | `JwtInterceptor.preHandle` |
| 数据权限 | `DataScopes.apply()` 对 `SELF` 追加 `owner_id = 当前用户`、对 `TEAM` 追加 `owner_id IN teamIds`；`verifyOwner()` 校验单条归属 | `security/DataScopes.java` |

- `LoginUser(id, username, nickname, permissions:Set<String>, dataScope, teamIds:List<Long>)`；`isAdmin()` = `dataScope==ALL && permissions.contains("system:manage")`；`teamIds` 为 `TEAM` 数据范围下可见成员（含自己与递归下级，`AuthServiceImpl.teamMemberIds` 计算）。
- JWT 每次请求由 `JwtInterceptor` 调用 `authService.loadUser` 重新加载权限，角色变更即时生效。
- `FollowController` 额外按 `bizType` 动态映射 `lead/customer/opportunity` + `:view/:edit` 校验。

### 5.3.5 元数据驱动

- 销售阶段、字段选项：`sys_config`（`config_type/config_key/config_value/extra/sort_order`），前端按 type 拉取渲染下拉，后端 `OpportunityServiceImpl.stage()` 读取概率。
- 线索转化映射：`crm_lead_field_mapping`（`source_field/target_field/enabled`）。

### 5.3.6 统一响应、全局异常、参数校验

- **统一响应** `common/ApiResponse.java`：`{ code, message, data, timestamp }`，`code=0` 表示成功。
- **全局异常** `common/GlobalExceptionHandler.java`：
  - `BizException` → 按其 `code` 映射 HTTP 状态（4xx 沿用，其余 400）；
  - `MethodArgumentNotValidException/BindException` → 400，拼接字段错误；
  - `ConstraintViolationException/HttpMessageNotReadableException/IllegalArgumentException` → 400；
  - `NoResourceFoundException` → 404；其余 → 500（记录堆栈，不泄露细节）。
- **参数校验**：实体/DTO 上的 `jakarta.validation` 注解（`@NotBlank/@NotNull/@Email/@Size/@DecimalMin/@Min/@Max`）+ 控制器 `@Valid`。导入接口内部走 `service.create()`，不经过 `@Valid`，故 `fromRow()` 单独复用了公司名/联系人/电话长度与邮箱格式校验；`GlobalExceptionHandler` 另对 `DataIntegrityViolationException` 兜底返回 400（字段超长等）。

### 5.3.7 JWT 鉴权流程

```mermaid
sequenceDiagram
  participant U as 用户
  participant A as AuthController
  participant S as AuthServiceImpl
  participant R as Redis
  participant I as JwtInterceptor
  participant API as 业务接口
  U->>A: POST /api/auth/login
  A->>S: login(user, pwd)
  S->>S: BCrypt 校验 + status=1
  S->>S: 生成 jti + JWT (sub=userId, exp=12h)
  S->>R: SET crm:token:{jti} = userId (TTL 12h)
  S-->>U: { token, user }
  U->>I: 请求 /api/** 带 Authorization: Bearer <token>
  I->>I: 解析 JWT → 校验 Redis 存在 jti
  I->>S: loadUser(sub) 加载权限/数据范围
  I->>I: 校验 @RequirePermission
  I->>API: 放行，写入 AuthContext(ThreadLocal)
  API-->>U: 业务响应
```

- 密钥：`JwtService.init()` 要求 `secret >= 32` 字节，`Keys.hmacShaKeyFor` 生成 HMAC Key；`signWith(key)` 按密钥长度选 HS256/HS512。
- 注销：`POST /api/auth/logout` 删除 Redis 中 jti，token 立即失效。
- 拦截范围：`WebConfig.addInterceptors` 对 `/api/**` 生效，排除 `/api/auth/login`、`/api/health`。**MCP 不在 `/api/**` 下，由 `McpController` 独立令牌鉴权**。

### 5.3.8 MCP Server 实现

**文件**：`mcp/McpController.java`、`mcp/McpService.java`

- **协议**：MCP Streamable HTTP，JSON-RPC 2.0，协议版本 `2025-03-26`；端点 `POST /mcp`（普通请求）、`GET /mcp`（SSE 流）、`DELETE /mcp`（结束会话）。
- **方法**：`initialize`（返回 `protocolVersion/capabilities/serverInfo/instructions` 并下发 `Mcp-Session-Id`）、`ping`、`tools/list`、`tools/call`。
- **鉴权**：`Authorization: Bearer <MCP_TOKEN>` 或 `X-MCP-Token`，使用 `MessageDigest.isEqual` **常量时间比较**；失败返回 401 `-32001`。
- **工具注册**：`McpService.definitions(enabledTools)` 定义 5 个工具，按 `crm.mcp.enabled-tools` 过滤；`tools/call` 再次校验工具是否开放。
- **参数校验**：`McpService` 中 `required()`/`longRequired()`/`longValue()` 校验必填与类型，错误经 `McpController` 包装为 `-32602`。

### 5.3.9 CRM Skills 与 Webhook

- **Skills**（`AiController` + `AiServiceImpl`）：以当前用户 JWT 回调本机 REST（`RestClient` → `http://127.0.0.1:${server.port}`），天然复用 RBAC 与数据权限。
  - `POST /api/skills/natural-lead`：正则解析公司/联系人/电话/邮箱/意向产品/意向等级后建线索；
  - `POST /api/skills/duplicate-check`：公司名/电话查重并给建议；
  - `GET /api/skills/follow-summary?bizType=&bizId=`：跟进次数、类型分布、最近内容与下一步；
  - `GET /api/skills/customer-summary/{id}`：客户 360 文本摘要。
- **Webhook**（`WebhookServiceImpl`）：`publish()` 在**事务提交后**（`TransactionSynchronization.afterCommit`）通过 `CompletableFuture` 异步投递；对每个启用的订阅，若 `events` 为 `*` 或包含该事件则 POST；带头 `X-CRM-Event`，配置 `secret` 时带 `X-CRM-Signature: sha256=<HMAC_SHA256_HEX>`（原文为完整 JSON 体）；结果写 `crm_webhook_log`。

### 5.3.10 事务与并发控制一览

| 场景 | 机制 | 位置 |
|---|---|---|
| 线索转化 | `SELECT ... FOR UPDATE` + `@Transactional` | `LeadMapper.lockById` / `LeadServiceImpl.convert` |
| 回款计划合计校验 | 合同行锁 + 合计校验 | `ContractMapper.lockById` / `PaymentServiceImpl.createPlan` |
| 到账登记防超额 | 计划行锁 + 剩余金额校验 | `PaymentPlanMapper.lockById` / `PaymentServiceImpl.receive` |
| 审批提交/处理 | 实例/任务行锁 | `ApprovalInstanceMapper/ApprovalTaskMapper` |
| 逻辑删除 | MyBatis-Plus `@TableLogic` + 全局配置 | `BaseEntity` / `application.yml` |
| 公共字段填充 | `MetaObjectHandler` 自动填 `created_at/updated_at/tenant_id/deleted` | `MybatisConfig` |

## 5.4 前端架构

**目录**（`frontend/src`）：

| 路径 | 职责 |
|---|---|
| `main.ts` | 挂载 App，注册 Router、Element Plus（中文 locale） |
| `App.vue` | 仅 `<RouterView/>` |
| `router/index.ts` | 路由表 + 登录守卫（`crm_token` 存在才可进入） |
| `api/http.ts` | axios 实例（`baseURL:'/'`、30s 超时）、请求加 `Bearer`、响应统一解包 `data`、401 跳登录 |
| `auth.ts` | 轻量响应式登录态 `authState`（`reactive`），`loadCurrentUser()`、`logout()` |
| `types.ts` | 前端 TypeScript 模型（Lead/Customer/Opportunity/Contract/PaymentPlan/…） |
| `layout/AppLayout.vue` | 侧边栏 + 顶栏布局 |
| `views/*.vue` | 登录、概览、线索、客户、商机、合同、回款 7 个页面 |

- **状态管理**：**未使用 Pinia/Vuex**，仅用 `reactive` + `localStorage`（`crm_token`、`crm_nickname`）。
- **路由**：`/login` 与 `/`（`AppLayout` 下含 6 个子页：dashboard/leads/customers/opportunities/contracts/payments），`createWebHistory` 模式，需 nginx `try_files ... /index.html`。
- **组件**：页面内直接使用 Element Plus（Table/Dialog/Drawer/Form/Timeline/Progress 等），概览页用 ECharts 绘制漏斗。

## 5.5 数据库设计要点

- 引擎 `InnoDB`，字符集 `utf8mb4 / utf8mb4_unicode_ci`。
- 所有业务表继承公共列：`id`（自增）、`tenant_id`、`created_at`、`updated_at`、`deleted`（逻辑删除）。
- 索引：`owner_id`、`company_name`、`phone`、`customer_id`、`opportunity_id`、`due_date+status` 等普通索引；唯一约束仅 `sys_*` 的用户名/角色码/菜单码/配置、`crm_contract.contract_no`、`crm_quote.quote_no`。**`crm_lead`/`crm_customer` 的公司名、电话无唯一约束**，查重依赖应用层（并发下有重复风险）。
- 无物理外键，关联完整性由应用维护。

---

# 第六章：业务使用指南

## 6.1 登录与账号

- 默认账号：`admin` / `admin123`（`data.sql` 中为 BCrypt 哈希，角色 `ADMIN`，数据范围 `ALL`）。
- 登录页：`http://<server-ip>/`，输入用户名密码进入工作台。
- **首次上线务必修改默认凭据**。⚠️ 当前版本**未提供「修改密码」接口/页面**（代码中未发现），如需改密，请由 DBA 用 BCrypt 生成新哈希后 `UPDATE sys_user SET password=?`，或按第五章补开发接口。
- 新增账号（需 `system:manage`，API 方式）：
  ```bash
  # 创建用户（密码≥8位）
  curl -X POST http://<ip>/api/system/users -H "Authorization: Bearer $TOKEN" \
    -H 'Content-Type: application/json' \
    -d '{"username":"sales01","nickname":"销售员01","password":"<初始密码>","status":1}'
  # 分配角色（roleId: 1=ADMIN, 2=SALES, 或自建）
  curl -X POST http://<ip>/api/system/users/{userId}/roles/2 -H "Authorization: Bearer $TOKEN"
  # 给角色分配菜单（SALES 默认无菜单，需逐项授权）
  curl -X POST http://<ip>/api/system/roles/2/menus/2 -H "Authorization: Bearer $TOKEN"   # lead:view
  ```

> 注意：`SALES` 角色默认**没有任何菜单权限**，若只分配角色不分配菜单，该用户登录后无任何业务权限。

## 6.2 各模块操作

**数据概览**：进入即展示「新增线索/新增商机/赢单数量/实际回款」四项指标（按日/周/月/年切换）与销售漏斗（ECharts）。数据来自 `GET /api/dashboard`。

**线索管理**：
1. 「新建线索」填写公司名称（必填）、联系人、电话、邮箱、来源渠道、意向等级、意向产品、负责人；
2. 弹窗底部「智能查重」调用 `POST /api/skills/duplicate-check` 给出建议；
3. 列表「跟进」打开抽屉，录入电话/拜访/邮件跟进与下一步计划，历史以时间线展示；
4. 「转化」弹出确认，生成客户+联系人+商机（商机名默认为「意向产品+销售商机」，阶段 DISCOVERY）；
5. 支持「导入」（xlsx/xls/csv）、「导出」（xlsx）、勾选后「批量分配」给负责人。

**客户与联系人**：
- 「新建客户」维护公司名称、行业、规模、等级、类型、来源、地区、负责人、标签；
- 「联系人」抽屉可增删联系人（姓名必填），维护决策链（决策人/影响人/使用人）；
- 「添加协作人」将其他用户加入客户协作；
- 「360 视图」聚合：商机、合同、回款、来源线索、跟进时间线、商机金额与累计回款。

**商机**：
- 「新建商机」选择关联客户、金额、销售阶段、人工赢率、预计成交日；
- 「变更阶段」按配置阶段推进，系统重算赢率并写阶段历史；
- 「详情」抽屉内可「关联产品」（选产品+数量+成交单价）、记录「竞争对手」、查看「阶段历史」。

**合同**：
- 「新建合同」可关联商机（自动带出客户与金额）、填写合同编号（留空自动生成 `HT+日期+序列`）、金额、签订/生效/到期日期；
- 「提交审批」进入默认审批流，合同锁定编辑（状态 `APPROVING`）；
- 「生成报价」基于商机产品生成 HTML 报价单并新窗口打开；
- 「附件」上传（支持 pdf/doc/docx/xls/xlsx/png/jpg/jpeg）；
- 「待办审批」弹窗处理通过/驳回并填写意见。

**回款与发票**（4 个 Tab）：
- 「回款计划」：按合同新建分期计划（期次/金额/应收日期），列表显示进度条与状态（待回款/部分回款/已结清/已逾期）；
- 「登记到账」：录入金额（≤剩余可收）、到账时间、流水号、备注；
- 「实际到账」：查看到账明细；
- 「开票记录」「发票抬头」：维护开票与抬头信息。

**产品**：无独立页面，产品在商机详情中引用；产品维护走 `GET/POST/DELETE /api/products`。

**审批流配置**：无前端页面，通过 `GET/POST /api/approvals/flows`、`/api/approvals/nodes` 配置（需 `system:manage`）。

## 6.3 典型场景：从线索到回款

1. 线索页「新建线索」→ 填公司/联系人/电话/来源，保存；
2. 点「跟进」录入首次电话沟通，再录一次拜访，状态自动变「跟进中」；
3. 点「转化」→ 系统生成客户、主联系人、初始商机（DISCOVERY）；
4. 商机页打开该商机「详情」→「关联产品」加产品与成交价，回列表「变更阶段」逐步推进到「赢单」；
5. 合同页「新建合同」→ 选关联商机（自动带客户/金额）→ 保存 →「提交审批」→「待办审批」通过（合同生效）；
6. 回款页「新建回款计划」按合同建 3 期 → 逐期「登记到账」（支持部分/结清，逾期由定时任务标记）；
7. 回客户「360 视图」核对商机、合同、回款汇总；数据概览查看赢单与回款指标。

## 6.4 Excel 导入导出格式

**导入**（`POST /api/leads/import`，字段 `file`；支持 xlsx/xls/csv）：
- 首行为表头；列名支持中英文，如 `公司名称`（或 `companyName`，必填）、`联系人`、`电话`（或 `手机号`）、`邮箱`、`来源渠道`、`意向产品`、`意向等级`。
- 返回 `{total, success, failed, errors:[...]}`，错误行格式「第N行：原因」，最多返回 30 条错误。
- CSV 需 UTF-8（自动去 BOM）。

**导出**（`GET /api/leads/export?format=xlsx|csv`）：列依次为 `公司名称,联系人,电话,邮箱,来源渠道,意向产品,意向等级,跟进状态,负责人,创建时间`，最多 10000 行，按数据权限过滤。

## 6.5 AI 助手接入（在 WorkBuddy 等 MCP 客户端中调用）

- 在支持 MCP Streamable HTTP 的客户端中配置：
  - URL：`http://<server-ip>/mcp`
  - Header：`Authorization: Bearer <CRM_MCP_TOKEN>`（或 `X-MCP-Token`）
- 客户端先 `initialize`，再 `tools/list` 获取工具，`tools/call` 调用（详见第七章）。
- Skills 通过 REST 直接调用（需登录态 Bearer token），如：
  ```bash
  curl -X POST http://<ip>/api/skills/natural-lead -H "Authorization: Bearer <USER_TOKEN>" \
    -H 'Content-Type: application/json' \
    -d '{"text":"为深圳智联科技有限公司创建线索，联系人王建国，电话13800001111，意向产品企业咨询，高意向"}'
  ```

---

# 第七章：API 与 MCP 参考

## 7.1 鉴权方式

| 方式 | 适用 | 说明 |
|---|---|---|
| `Authorization: Bearer <JWT>` | 所有 `/api/**`（除 login/health） | 登录获取，默认 12 小时有效，注销即失效 |
| `Authorization: Bearer <MCP_TOKEN>` 或 `X-MCP-Token: <MCP_TOKEN>` | `/mcp` | 独立令牌，与用户 JWT 无关 |
| 无鉴权 | `POST /api/auth/login`、`GET /api/health` | 公开 |

统一响应：`{ "code": 0, "message": "成功", "data": ..., "timestamp": 毫秒 }`。

## 7.2 REST API 清单

> 权限列中的 `@RequirePermission` 为控制器方法要求；未标注者仅需登录。

### 认证
| 方法 | 路径 | 参数 | 说明 |
|---|---|---|---|
| POST | `/api/auth/login` | `{username,password}` | 登录，返回 `{token,user}` |
| GET | `/api/auth/me` | — | 当前用户（`LoginUser`） |
| POST | `/api/auth/logout` | — | 注销（删除 Redis jti） |
| GET | `/api/health` | — | 健康检查（DB/Redis） |

### 线索（`lead:*`）
| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/api/leads` | `lead:view` | 分页 `current,size,keyword,status,ownerId` |
| POST | `/api/leads` | `lead:edit` | 新建（查重） |
| GET | `/api/leads/{id}` | `lead:view` | 详情 |
| PUT | `/api/leads/{id}` | `lead:edit` | 编辑（已转化不可改） |
| DELETE | `/api/leads/{id}` | `lead:edit` | 删除（已转化不可删） |
| GET | `/api/leads/duplicates` | `lead:view` | 查重 `companyName,phone,excludeId`；返回精确命中 + `similarLeads` 相似公司名（规范化模糊匹配） |
| PUT | `/api/leads/assign` | `lead:edit` | 批量分配 `{ids:[],ownerId}` |
| POST | `/api/leads/{id}/follows` | `lead:edit` | 新增跟进 `{followType,followTime,content,nextPlan}` |
| GET | `/api/leads/{id}/follows` | `lead:view` | 跟进列表 |
| POST | `/api/leads/{id}/convert` | `lead:convert` | 转化 `{ownerId?}` |
| POST | `/api/leads/import` | `lead:edit` | 导入（multipart `file`） |
| GET | `/api/leads/export` | `lead:view` | 导出 `format=xlsx|csv` |
| GET | `/api/leads/mappings` | `lead:view` | 转化字段映射 |

### 客户（`customer:*`）
| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/api/customers` | `customer:view` | 分页 `keyword,level,ownerId` |
| POST | `/api/customers` | `customer:edit` | 新建（同名拦截） |
| GET | `/api/customers/{id}` | `customer:view` | 详情 |
| PUT | `/api/customers/{id}` | `customer:edit` | 编辑 |
| DELETE | `/api/customers/{id}` | `customer:edit` | 删除（有商机拦截） |
| GET | `/api/customers/{id}/contacts` | `customer:view` | 联系人列表 |
| POST | `/api/customers/contacts` | `customer:edit` | 保存联系人 |
| DELETE | `/api/customers/contacts/{id}` | `customer:edit` | 删除联系人 |
| POST | `/api/customers/{id}/collaborators` | `customer:edit` | 加协作人 `{userId}` |
| GET | `/api/customers/{id}/360` | `customer:view` | 360 视图（含转化线索与客户跟进聚合） |

### 商机（`opportunity:*`）
| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/api/opportunities` | `opportunity:view` | 分页 `keyword,stage,customerId` |
| POST | `/api/opportunities` | `opportunity:edit` | 新建 |
| GET | `/api/opportunities/{id}` | `opportunity:view` | 详情 |
| PUT | `/api/opportunities/{id}` | `opportunity:edit` | 编辑（部分更新：`name/amount/expectedDate/ownerId` 可选，仅更新传入字段） |
| DELETE | `/api/opportunities/{id}` | `opportunity:edit` | 删除（非 OPEN 不可删） |
| PUT | `/api/opportunities/{id}/stage` | `opportunity:edit` | 变更阶段 `{stageCode,remark}` |
| GET | `/api/opportunities/{id}/products` | `opportunity:view` | 产品列表 |
| POST | `/api/opportunities/products` | `opportunity:edit` | 加产品 `{opportunityId,productId,quantity,price}` |
| DELETE | `/api/opportunities/products/{id}` | `opportunity:edit` | 移除产品 |
| GET | `/api/opportunities/{id}/competitors` | `opportunity:view` | 竞争对手 |
| POST | `/api/opportunities/competitors` | `opportunity:edit` | 记录竞争对手 |
| GET | `/api/opportunities/{id}/histories` | `opportunity:view` | 阶段历史 |

### 合同 / 报价（`contract:*`）
| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/api/contracts` | `contract:view` | 分页 `keyword,status,customerId` |
| POST | `/api/contracts` | `contract:edit` | 新建（编号可留空自动生成） |
| GET | `/api/contracts/{id}` | `contract:view` | 详情 |
| PUT | `/api/contracts/{id}` | `contract:edit` | 编辑（仅 DRAFT） |
| DELETE | `/api/contracts/{id}` | `contract:edit` | 删除（仅 DRAFT） |
| POST | `/api/contracts/{id}/attachments` | `contract:edit` | 上传附件（multipart `file`） |
| POST | `/api/contracts/{id}/approval` | `contract:edit` | 提交审批 |
| POST | `/api/contracts/quotes/{opportunityId}` | `contract:edit` | 生成报价单 |
| GET | `/api/contracts/quotes/{opportunityId}` | `contract:view` | 报价列表 |
| GET | `/api/contracts/quote-items/{quoteId}` | `contract:view` | 报价明细 |

### 回款 / 发票（`payment:*`）
| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/api/payments/plans` | `payment:view` | 计划分页 `contractId,status` |
| POST | `/api/payments/plans` | `payment:edit` | 新建计划（合计≤合同额） |
| PUT | `/api/payments/plans/{id}` | `payment:edit` | 编辑（已有到账不可改） |
| DELETE | `/api/payments/plans/{id}` | `payment:edit` | 删除（已有到账不可删） |
| POST | `/api/payments/records` | `payment:edit` | 登记到账 `{planId,amount,paidAt,...}` |
| GET | `/api/payments/records` | `payment:view` | 到账列表 `contractId` |
| POST | `/api/payments/invoice-titles` | `payment:edit` | 保存发票抬头 |
| GET | `/api/payments/invoice-titles` | `payment:view` | 抬头列表 `customerId` |
| POST | `/api/payments/invoices` | `payment:edit` | 保存开票记录 |
| GET | `/api/payments/invoices` | `payment:view` | 开票列表 `contractId` |

### 审批
| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| POST | `/api/approvals/submit` | `contract:edit` | 提交 `{bizType,bizId}` |
| POST | `/api/approvals/{id}/action` | `contract:approve` | 处理 `{approved,comment}` |
| GET | `/api/approvals/pending` | `contract:approve` | 待办列表 |
| GET | `/api/approvals/{id}` | `contract:view` | 实例详情 |
| GET | `/api/approvals/flows` | `contract:view` | 流程列表 |
| POST | `/api/approvals/flows` | `system:manage` | 保存流程 |
| GET | `/api/approvals/flows/{id}/nodes` | `contract:view` | 节点列表 |
| POST | `/api/approvals/nodes` | `system:manage` | 保存节点 |

### 产品 / 跟进 / 概览 / Skills
| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/api/products` | `product:view` | 产品分页 `keyword,category` |
| POST | `/api/products` | `product:edit` | 保存产品 |
| DELETE | `/api/products/{id}` | `product:edit` | 删除产品 |
| POST | `/api/follows` | 动态（`{domain}:edit`） | 通用跟进 `{bizType,bizId,followType,followTime,content}` |
| GET | `/api/follows` | 动态（`{domain}:view`） | `bizType,bizId` |
| GET | `/api/dashboard` | `dashboard:view` | `period=DAY/WEEK/MONTH/YEAR&date=yyyy-MM-dd` |
| POST | `/api/skills/natural-lead` | 登录 | `{text}` |
| POST | `/api/skills/natural-follow` | 登录 | `{text}`（解析公司名+跟进方式，创建 CUSTOMER 跟进） |
| POST | `/api/skills/duplicate-check` | 登录 | `{companyName,phone}` |
| GET | `/api/skills/follow-summary` | 登录 | `bizType,bizId` |
| GET | `/api/skills/customer-summary/{id}` | 登录 | 客户摘要 |

### 系统管理 / Webhook
| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/api/system/users` | 仅登录 | 用户选项（仅返回 `id/nickname`，收敛字段） |
| POST | `/api/system/users` | `system:manage` | 新建/更新用户（新建密码≥8位） |
| POST | `/api/system/users/{userId}/roles/{roleId}` | `system:manage` | 分配角色 |
| GET | `/api/system/roles` | `system:manage` | 角色列表 |
| POST | `/api/system/roles` | `system:manage` | 保存角色 |
| GET | `/api/system/menus` | `system:manage` | 菜单列表 |
| POST | `/api/system/roles/{roleId}/menus/{menuId}` | `system:manage` | 角色授权菜单 |
| GET | `/api/system/configs` | 仅登录 | 配置；公开字典类型放行，其余需管理员 |
| POST | `/api/system/configs` | `system:manage` | 保存配置 |
| POST | `/api/system/lead-mappings` | `system:manage` | 保存转化映射 |
| GET | `/api/webhooks` | `system:manage` | 订阅列表 |
| POST | `/api/webhooks` | `system:manage` | 保存订阅 |
| DELETE | `/api/webhooks/{id}` | `system:manage` | 删除订阅 |
| GET | `/api/webhooks/logs` | `system:manage` | 投递日志（最多 200 条） |

## 7.3 MCP tools 清单

| 工具 | 参数（* 必填） | 用途 |
|---|---|---|
| `create_lead` | `companyName*`、`contactName`、`phone`、`email`、`sourceChannel`、`productInterest`、`intentionLevel`、`ownerId` | 创建线索（走查重） |
| `query_customers` | `keyword`、`limit`（默认 20，上限 50） | 按公司名模糊查客户 |
| `update_opportunity_stage` | `opportunityId*`、`stageCode*`、`remark` | 更新商机阶段（重算赢率） |
| `create_follow` | `bizType*`、`bizId*`、`followType*`、`content*`、`nextPlan`、`followTime` | 录入跟进 |
| `sales_statistics` | `period`、`date` | 销售统计与漏斗 |

**调用示例**：

```bash
# 初始化
curl -s http://<ip>/mcp -H "Authorization: Bearer <MCP_TOKEN>" \
  -H 'Content-Type: application/json' -H 'Accept: application/json, text/event-stream' \
  -d '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-03-26","capabilities":{},"clientInfo":{"name":"agent","version":"1.0"}}}'

# 调用工具
curl -s http://<ip>/mcp -H "Authorization: Bearer <MCP_TOKEN>" \
  -H 'Content-Type: application/json' \
  -d '{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"sales_statistics","arguments":{"period":"MONTH"}}}'
```

返回结构：`result.content[0].text`（JSON 字符串）+ `result.structuredContent`（对象）+ `isError`。

## 7.4 Webhook 事件与回调格式

| 事件 | 触发点 |
|---|---|
| `lead.converted` | 线索转化成功（`LeadServiceImpl.convert`） |
| `opportunity.won` | 商机阶段变更为 `WON` |
| `contract.effective` | 合同审批最终通过、状态置 `EFFECTIVE` |
| `payment.received` | 登记实际到账（`PaymentServiceImpl.receive`） |

回调请求：
```http
POST <subscription.url>
Content-Type: application/json
X-CRM-Event: payment.received
X-CRM-Signature: sha256=<HMAC_SHA256_HEX>   # 仅当订阅配置了 secret

{"id":"<uuid>","event":"payment.received","timestamp":<ms>,"data":{"paymentId":6,"contractId":2,"planId":3,"amount":100000}}
```
- 订阅 `events` 填逗号分隔事件名或 `*`。
- 投递在业务事务提交后异步执行，结果落 `crm_webhook_log`（`response_status`、`success`、`error_message`）。
- 签名原文为**完整 JSON 请求体**，算法 `HmacSHA256`，`secret` 为订阅密钥。

---

# 第八章：运维与故障排查

## 8.1 日常运维

```bash
# 启动（脚本方式）
/opt/hc-crm/start.sh

# 停止
kill $(cat /opt/hc-crm/hc-crm.pid)

# 重启
kill $(cat /opt/hc-crm/hc-crm.pid) && sleep 2 && /opt/hc-crm/start.sh
```

**日志位置**：
- 控制台：`$APP_DIR/logs/hc-crm-console.log`（`start.sh` 重定向）。
- 应用日志：由 `logging.file.name: logs/hc-crm.log` 决定，是**相对路径**，实际写入 **进程工作目录** 下的 `logs/`。⚠️ 实测中因以 `start.sh` 从 `/home/linux` 启动，日志写到了 `/home/linux/logs/hc-crm.log`，而非 `$APP_DIR/logs/`。建议将 `logging.file.name` 改为绝对路径，或在 `start.sh` 中先 `cd "$APP_DIR"`。

**备份与恢复**（MySQL）：
```bash
# 备份
mysqldump -h <host> -P <port> -u hc_crm -p --single-transaction --routines hc_crm > hc_crm_$(date +%F).sql
# 恢复
mysql -h <host> -P <port> -u hc_crm -p hc_crm < hc_crm_2026-01-01.sql
```
附件目录 `crm.upload-dir`（默认 `./uploads`）也需一并备份。

## 8.2 监控要点

| 指标 | 观测方式 |
|---|---|
| 应用存活 | `GET /api/health`（`database`/`redis`/`status`） |
| 连接池 | Hikari 最大 20、最小 2、超时 5s；可开启 `logging.level.com.zaxxer.hikari=DEBUG` 观察 |
| 慢 SQL | 当前 `logging.level.com.hc.crm=info`，MyBatis SQL 不输出；如需排查，临时将 `logging.level.com.hc.crm.repository=debug` 打开（会大量输出） |
| 内存/GC | `jcmd <pid> GC.heap_info`、`jstat -gc <pid> 1000` |
| 磁盘 | 关注 `logs/` 与 `uploads/` 增长，配置 logrotate |

## 8.3 常见故障与排查

| 故障 | 现象 | 排查 |
|---|---|---|
| 服务起不来 | `start.sh` 报错退出 | `hc-crm-console.log`；确认 Java 17、`runtime.env` 中 `CRM_JWT_SECRET≥32`、`CRM_MCP_TOKEN≥24` |
| 连不上数据库 | `/api/health` `database=DOWN` | 检查连接串、账号密码、网络、`allowPublicKeyRetrieval=true` 是否保留 |
| Redis 不可用 | `redis=DOWN`、登录后立刻 401 | `redis-cli ping`；`application.yml` redis 地址 |
| 页面 502 | nginx 502 Bad Gateway | 后端未起或端口不符；`systemctl status nginx`、`tail -f /var/log/nginx/error.log` |
| 页面白屏/404 | 刷新子路由 404 | nginx 缺 `try_files $uri $uri/ /index.html` |
| 接口 401 | 「登录状态已失效」 | token 过期/被注销；重新登录；确认 Redis 中 `crm:token:<jti>` 存在 |
| 接口 403 | 「缺少操作权限」/「无权访问该数据」 | 角色未分配对应菜单，或数据不属于本人（SELF 范围） |
| 导入失败 | 返回 failed>0 | 看 `errors` 数组；常见公司名为空、重名/重电话 |
| MCP 401 | `-32001 MCP 令牌无效` | Header 是否带 `Authorization: Bearer <MCP_TOKEN>` 或 `X-MCP-Token`；令牌是否与 `runtime.env` 一致 |
| Webhook 未收到 | 无回调 | 查 `crm_webhook_log` 的 `success/error_message`；确认订阅 `enabled=1`、`events` 命中；URL 从服务器可访问 |

## 8.4 已知实现问题

下表问题 1~7 已在 P1/P2 修复中解决，问题 8、9 仍待处理：

| 编号 | 问题 | 状态 | 位置 |
|---|---|---|---|
| 1 | `GET /api/system` 用户/角色/菜单/配置越权可读 | ✅ 已修复（P1-5：roles/menus 加 `system:manage`，users 收敛为 `id/nickname`，configs 按公开字典白名单放行） | `SystemController` |
| 2 | 创建线索/客户/商机未校验 `ownerId` 归属 | ✅ 已修复（P1-4：创建强制归属 + 校验关联客户归属） | 各 Service `create` |
| 3 | 商机更新未保留 `winRate/forecastRate` | ✅ 已修复（P1-1） | `OpportunityServiceImpl.update` |
| 4 | 线索查重「先查后插」竞态 | ✅ 已修复（P1-2：生成列 + 唯一索引 + `DuplicateKeyException` 转换） | `LeadServiceImpl` + `crm_lead` |
| 5 | 删除未级联导致孤儿数据 | ✅ 已修复（P1-3：删除前检查下游 + 级联软删） | `CustomerServiceImpl.delete` |
| 6 | 字段无 `@Size`，超长触发 500 | ✅ 已修复（P2-1：实体加 `@Size` + `DataIntegrityViolationException` 兜底 400） | 各实体 + `GlobalExceptionHandler` |
| 7 | 导入不校验邮箱等格式 | ✅ 已修复（P2-2：`fromRow` 复用长度/邮箱校验） | `LeadServiceImpl.importFile` |
| 8 | 无「修改密码」接口 | ⚠️ 仍存在（需人工更新 BCrypt 哈希） | `AuthController` |
| 9 | 应用日志相对路径与约定目录不一致 | ⚠️ 仍存在（P3） | `application.yml` `logging.file.name` |

## 8.5 升级与迁移注意

- 升级前**备份数据库与 `uploads`**；`schema.sql` 只增不删，结构变更需单独迁移脚本。
- 密钥变更（`CRM_JWT_SECRET`）会使全部会话失效。
- 前端升级后需替换 nginx `root` 下的 `dist` 并清浏览器缓存（静态资源名带 hash，一般无需强刷）。
- 数据库迁移到新主机时，同步更新 `spring.datasource.url` 并重启。

---

# 第九章：附录

## 9.1 目录结构速查

```text
hc-crm/
├── pom.xml                     # Maven 构建（jar 打包，finalName=hc-crm）
├── schema.sql                  # 全量 DDL（30 表，CREATE IF NOT EXISTS）
├── data.sql                    # 种子数据（账号/角色/菜单/阶段/审批流/产品）
├── install.sh                  # 交互式一键安装脚本
├── migration/                  # 已有环境增量迁移（唯一索引、团队数据范围等）
├── start.sh                    # 启动脚本（读 runtime.env、校验密钥、健康检查）
├── nginx.conf                  # 静态托管 + /api、/mcp 反代
├── README.md                   # 项目说明
├── LICENSE                     # MIT
├── src/main/java/com/hc/crm/
│   ├── CrmApplication.java     # 启动类（@EnableAsync/@EnableScheduling）
│   ├── common/                 # ApiResponse/BaseEntity/BizException/GlobalExceptionHandler
│   ├── config/                 # CrmProperties/JwtInterceptor/MybatisConfig/WebConfig
│   ├── security/               # AuthContext/DataScopes/JwtService/LoginUser/RequirePermission
│   ├── domain/                 # 25 个实体
│   ├── repository/             # Mapper（BaseMapper + 行锁 SQL）
│   ├── service/ + service/impl # 业务接口与实现
│   ├── controller/             # 12 个 REST 控制器
│   └── mcp/                    # McpController/McpService
├── src/main/resources/
│   ├── application.yml         # （gitignore）真实配置
│   ├── application-example.yml # 配置模板
│   └── mapper/DashboardMapper.xml
├── src/test/java/...           # 单测（线索转化/审批/赢率/回款/JWT）
└── frontend/
    ├── package.json / vite.config.ts / tsconfig.json / index.html
    └── src/{main.ts,App.vue,api,router,auth.ts,types.ts,layout,views,styles.css}
```

## 9.2 环境变量与配置速查

| 变量 | 必填 | 要求 | 说明 |
|---|---|---|---|
| `CRM_JWT_SECRET` | 是 | ≥32 字节 | JWT 签名密钥 |
| `CRM_MCP_TOKEN` | 是 | ≥24 字节 | MCP 访问令牌 |
| `CRM_MCP_TOOLS` | 否 | 逗号分隔 | 开放的 MCP 工具 |
| `CRM_UPLOAD_DIR` | 否 | 目录路径 | 附件目录，默认 `./uploads` |
| `JAVA_OPTS` | 否 | JVM 参数 | 默认 `-Xms256m -Xmx512m -XX:+UseG1GC ...` |

## 9.3 术语表

| 术语 | 含义 |
|---|---|
| L2C | Lead to Cash，线索到回款的全流程 |
| MCP | Model Context Protocol，模型上下文协议（此处为 Streamable HTTP 实现） |
| JWT | JSON Web Token，登录凭证 |
| RBAC | 基于角色的访问控制 |
| 数据范围 | `ALL`（全部）/`SELF`（仅本人） |
| 逻辑删除 | `deleted=1` 标记删除，数据物理保留 |
| Forecast Rate | 系统预测赢率（按阶段概率+活跃度+日期+金额计算） |
| SSO/SSE | Server-Sent Events，MCP 的 `GET /mcp` 流式端点使用 |

## 9.4 变更记录

| 版本 | 日期 | 说明 |
|---|---|---|
| 1.5.0 | 2026-11-29 | 新增修改密码接口（`POST /api/auth/change-password`）与用户完整列表接口（`GET /api/system/users/full`）；前端新增「用户管理」页面与「修改密码」弹窗 |
| 1.4.0 | 2026-11-29 | 修复 5 项 P1 与 7 项 P2 缺陷；新增交互式 `install.sh`；支持 TEAM 数据范围、`natural-follow` 技能、商机部分更新；新增 P1/P2 数据库迁移脚本；补充一键安装与使用说明 |
| 1.0 | 2026-11-29 | 首版，基于 `hc-crm 1.0.0` 源码与配置编写；已核对 `pom.xml`、`application.yml`、`schema.sql`、`data.sql`、`start.sh`、`nginx.conf`、全部 Controller/Service/Mapper/Entity 及前端源码 |

---

> **文档准确性声明**：本文档中所有路径、类名、方法名、配置项、API 端点、字段名、默认值均来自项目实际代码与脚本。目标数据库 `hc_crm@192.168.31.118:3306`（MySQL **8.0.12**，字符集 utf8mb4）已初始化，`SHOW TABLES` 为 **30 张表**，`DESC` 核对 `crm_lead`/`crm_opportunity`/`crm_contract`/`crm_payment_plan`/`sys_user` 等核心表与项目 `schema.sql` 一致。全新/空库环境部署前须先执行 `schema.sql` + `data.sql`。凡标注「未发现」的能力，均已在源码中确认不存在。
