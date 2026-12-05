#!/usr/bin/env bash
#======================================================================
# HC CRM 交互式一键安装脚本
# 目标系统：Ubuntu / Debian（apt）
#
# 用法：
#   sudo ./install.sh                          # 全交互
#   sudo ./install.sh --mysql-host=10.0.0.5 \
#       --mysql-root-user=root --mysql-root-pass=xxx \
#       --company="某科技有限公司" --db-pass=xxx  # 参数化（跳过对应交互）
#
# 说明：
#   - 全量部署：openjdk-17、nginx、redis-server，MySQL 按需安装或复用已有实例。
#   - 幂等：已安装组件、已存在库表、已生成的密钥/配置均自动跳过。
#   - 使用预编译产物：脚本同目录需自带 hc-crm.jar 与 frontend/dist/。
#======================================================================
set -uo pipefail

#----------------------------------------------------------------------
# 常量与默认值
#----------------------------------------------------------------------
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
APP_NAME="hc-crm"
DEFAULT_APP_DIR="/opt/hc-crm"
DB_NAME="hc_crm"
DB_USER="hc_crm"
COMPANY_DEFAULT="HC CRM"
MYSQL_PORT_DEFAULT="3306"
MYSQL_ROOT_USER_DEFAULT="root"

# 颜色
C_RESET=$'\033[0m'; C_BOLD=$'\033[1m'; C_RED=$'\033[31m'
C_GREEN=$'\033[32m'; C_YELLOW=$'\033[33m'; C_CYAN=$'\033[36m'

# 参数变量
ARG_MYSQL_HOST=""
ARG_MYSQL_PORT=""
ARG_MYSQL_ROOT_USER=""
ARG_MYSQL_ROOT_PASS=""
ARG_DB_PASS=""
ARG_APP_DIR=""
ARG_COMPANY=""
ARG_NON_INTERACTIVE=0

# 运行时配置
CFG_MYSQL_MODE=""          # local / remote
CFG_MYSQL_HOST=""
CFG_MYSQL_PORT=""
CFG_MYSQL_ROOT_USER=""
CFG_MYSQL_ROOT_PASS=""
CFG_DB_PASS=""
CFG_APP_DIR=""
CFG_COMPANY=""

#----------------------------------------------------------------------
# 输出与工具函数
#----------------------------------------------------------------------
info()  { printf '%s\n' "${C_CYAN}[信息]${C_RESET} $*"; }
ok()    { printf '%s\n' "${C_GREEN}[完成]${C_RESET} $*"; }
warn()  { printf '%s\n' "${C_YELLOW}[提示]${C_RESET} $*"; }
err()   { printf '%s\n' "${C_RED}[错误]${C_RESET} $*" >&2; }
die()   { err "$*"; exit 1; }

ask() {
  local prompt="$1" default="$2" answer=""
  if [[ -n "$default" ]]; then
    read -rp "${prompt} [${default}]: " answer
    answer="${answer:-$default}"
  else
    read -rp "${prompt}: " answer
  fi
  printf '%s' "$answer"
}

ask_hidden() {
  local prompt="$1" answer=""
  read -rsp "${prompt}: " answer; echo
  printf '%s' "$answer"
}

confirm() {
  local prompt="$1" default="${2:-y}" answer=""
  read -rp "${prompt} (y/n) [${default}]: " answer
  answer="${answer:-$default}"
  [[ "$answer" =~ ^[Yy] ]]
}

rand_hex() { openssl rand -hex "${1:-16}" 2>/dev/null || tr -dc 'a-f0-9' < /dev/urandom | head -c $(( ${1:-16} * 2 )); }

# 校验企业名称：非空、≤30 字符、不含特殊符号
valid_company() {
  local name="$1"
  [[ -n "$name" ]] || return 1
  [[ ${#name} -le 30 ]] || return 1
  printf '%s' "$name" | grep -qE "[/\\\\&|;\$\`\"']" && return 1
  return 0
}

section() { printf '\n%s\n' "${C_BOLD}== ${1} ==${C_RESET}"; }

#----------------------------------------------------------------------
# 参数解析
#----------------------------------------------------------------------
parse_args() {
  for arg in "$@"; do
    case "$arg" in
      --mysql-host=*)      ARG_MYSQL_HOST="${arg#*=}" ;;
      --mysql-port=*)      ARG_MYSQL_PORT="${arg#*=}" ;;
      --mysql-root-user=*) ARG_MYSQL_ROOT_USER="${arg#*=}" ;;
      --mysql-root-pass=*) ARG_MYSQL_ROOT_PASS="${arg#*=}" ;;
      --db-pass=*)         ARG_DB_PASS="${arg#*=}" ;;
      --app-dir=*)         ARG_APP_DIR="${arg#*=}" ;;
      --company=*)         ARG_COMPANY="${arg#*=}" ;;
      --non-interactive)   ARG_NON_INTERACTIVE=1 ;;
      -h|--help)           usage; exit 0 ;;
      *)                   die "未知参数：$arg" ;;
    esac
  done
}

usage() {
  cat <<'EOF'
用法：sudo ./install.sh [选项]

选项：
  --mysql-host=HOST         复用远程 MySQL 主机（提供则跳过本机安装）
  --mysql-port=PORT         远程 MySQL 端口（默认 3306）
  --mysql-root-user=USER    远程 MySQL 管理员账号（默认 root）
  --mysql-root-pass=PASS    远程 MySQL 管理员密码
  --db-pass=PASS            业务账号 hc_crm 密码（非交互模式必填）
  --app-dir=DIR             应用部署目录（默认 /opt/hc-crm）
  --company=NAME            企业名称（替换前端品牌名）
  --non-interactive         非交互模式（缺失项用默认，必填缺失则报错）
EOF
}

#----------------------------------------------------------------------
# 环境检查
#----------------------------------------------------------------------
check_root() {
  [[ "${EUID}" -eq 0 ]] || die "请以 root 运行：sudo ./install.sh"
}

detect_os() {
  command -v apt-get >/dev/null 2>&1 || die "仅支持 Ubuntu / Debian（未检测到 apt-get）"
  info "检测到 apt 包管理器"
}

#----------------------------------------------------------------------
# 交互收集配置
#----------------------------------------------------------------------
collect_config() {
  section "基础配置"

  CFG_APP_DIR="${ARG_APP_DIR:-$(ask "应用部署目录" "$DEFAULT_APP_DIR")}"
  CFG_COMPANY="${ARG_COMPANY:-$(ask "企业名称（替换前端品牌名）" "$COMPANY_DEFAULT")}"

  while ! valid_company "$CFG_COMPANY"; do
    if [[ "$ARG_NON_INTERACTIVE" -eq 1 ]]; then
      die "企业名称非法或为空：$CFG_COMPANY"
    fi
    warn "企业名称不能为空、不能超过 30 字符、不能含 / \\ & | ; 反引号 引号"
    CFG_COMPANY="$(ask "企业名称" "$COMPANY_DEFAULT")"
  done

  if [[ -n "$ARG_DB_PASS" ]]; then
    CFG_DB_PASS="$ARG_DB_PASS"
  elif [[ "$ARG_NON_INTERACTIVE" -eq 1 ]]; then
    die "非交互模式下业务账号密码必填（--db-pass）"
  else
    CFG_DB_PASS="$(ask_hidden "业务数据库账号 ${DB_USER} 密码")"
    while [[ -z "$CFG_DB_PASS" ]]; do
      warn "业务账号密码不能为空"
      CFG_DB_PASS="$(ask_hidden "业务数据库账号 ${DB_USER} 密码")"
    done
  fi

  # MySQL 位置：参数提供 host 视为远程
  if [[ -n "$ARG_MYSQL_HOST" ]]; then
    CFG_MYSQL_MODE="remote"
    CFG_MYSQL_HOST="$ARG_MYSQL_HOST"
    CFG_MYSQL_PORT="${ARG_MYSQL_PORT:-$MYSQL_PORT_DEFAULT}"
    CFG_MYSQL_ROOT_USER="${ARG_MYSQL_ROOT_USER:-$MYSQL_ROOT_USER_DEFAULT}"
    CFG_MYSQL_ROOT_PASS="$ARG_MYSQL_ROOT_PASS"
  elif [[ "$ARG_NON_INTERACTIVE" -eq 1 ]]; then
    CFG_MYSQL_MODE="local"
  else
    echo
    echo "  请选择 MySQL 方式："
    echo "    1) 本机安装 MySQL（发行版默认 8.4 LTS）"
    echo "    2) 复用已有 MySQL（远程 / 已有实例）"
    local choice
    read -rp "  请输入 1 或 2 [1]: " choice
    choice="${choice:-1}"
    if [[ "$choice" == "2" ]]; then CFG_MYSQL_MODE="remote"; else CFG_MYSQL_MODE="local"; fi
  fi

  # 远程模式补全连接信息
  if [[ "$CFG_MYSQL_MODE" == "remote" ]]; then
    CFG_MYSQL_HOST="${CFG_MYSQL_HOST:-$(ask "MySQL 主机地址" "")}"
    [[ -n "$CFG_MYSQL_HOST" ]] || die "MySQL 主机地址不能为空"
    CFG_MYSQL_PORT="${CFG_MYSQL_PORT:-$(ask "MySQL 端口" "$MYSQL_PORT_DEFAULT")}"
    CFG_MYSQL_ROOT_USER="${CFG_MYSQL_ROOT_USER:-$(ask "MySQL 管理员账号" "$MYSQL_ROOT_USER_DEFAULT")}"
    if [[ -z "$CFG_MYSQL_ROOT_PASS" ]]; then
      if [[ "$ARG_NON_INTERACTIVE" -eq 1 ]]; then
        die "非交互模式下远程 MySQL 管理员密码必填（--mysql-root-pass）"
      fi
      CFG_MYSQL_ROOT_PASS="$(ask_hidden "MySQL 管理员密码")"
    fi
  fi
}

#----------------------------------------------------------------------
# 安装系统组件（幂等）
#----------------------------------------------------------------------
pkg_installed() { dpkg -s "$1" >/dev/null 2>&1 && dpkg -s "$1" 2>/dev/null | grep -q 'install ok installed'; }

install_pkg() {
  local pkg="$1"
  if pkg_installed "$pkg"; then
    ok "$pkg 已安装，跳过"
  else
    info "安装 $pkg ..."
    export DEBIAN_FRONTEND=noninteractive
    apt-get update -y >/dev/null
    apt-get install -y "$pkg" || die "安装 $pkg 失败"
    ok "$pkg 安装完成"
  fi
}

# 尝试安装（失败返回非 0，不中断），用于多候选包名
try_install_pkg() {
  local pkg="$1"
  if pkg_installed "$pkg"; then return 0; fi
  export DEBIAN_FRONTEND=noninteractive
  apt-get install -y "$pkg" >/dev/null 2>&1
}

install_deps() {
  section "安装系统组件"
  install_pkg openjdk-17-jre-headless
  install_pkg nginx
  install_pkg redis-server

  if [[ "$CFG_MYSQL_MODE" == "local" ]]; then
    install_pkg mysql-server
  else
    try_install_pkg mysql-client \
      || try_install_pkg default-mysql-client \
      || try_install_pkg mariadb-client \
      || warn "未找到 mysql 客户端包，后续连接校验可能失败"
  fi

  command -v openssl >/dev/null 2>&1 || install_pkg openssl
}

#----------------------------------------------------------------------
# MySQL 处理
#----------------------------------------------------------------------
# 统一执行 SQL（本机用 root@localhost，远程用指定主机）
db_exec() {
  if [[ "$CFG_MYSQL_MODE" == "local" ]]; then
    MYSQL_PWD="${CFG_MYSQL_ROOT_PASS:-}" mysql -uroot "$@"
  else
    MYSQL_PWD="$CFG_MYSQL_ROOT_PASS" mysql -h"$CFG_MYSQL_HOST" -P"$CFG_MYSQL_PORT" -u"$CFG_MYSQL_ROOT_USER" "$@"
  fi
}

db_dump() {
  if [[ "$CFG_MYSQL_MODE" == "local" ]]; then
    MYSQL_PWD="${CFG_MYSQL_ROOT_PASS:-}" mysqldump -uroot "$@"
  else
    MYSQL_PWD="$CFG_MYSQL_ROOT_PASS" mysqldump -h"$CFG_MYSQL_HOST" -P"$CFG_MYSQL_PORT" -u"$CFG_MYSQL_ROOT_USER" "$@"
  fi
}

# 本机安装：root 由 auth_socket 改为密码认证（随机密码）
setup_local_mysql_root() {
  section "初始化本机 MySQL root 密码"
  local pw_file="$SCRIPT_DIR/mysql_root_password.txt"

  # 幂等：已有密码文件且能验证通过则跳过
  if [[ -f "$pw_file" ]]; then
    CFG_MYSQL_ROOT_PASS="$(grep -oE '[0-9a-f]{24}' "$pw_file" | tail -1)"
    if [[ -n "$CFG_MYSQL_ROOT_PASS" ]] && MYSQL_PWD="$CFG_MYSQL_ROOT_PASS" mysql -uroot -e "SELECT 1" >/dev/null 2>&1; then
      ok "root 密码已设置，跳过"
      return
    fi
  fi

  # root 仍可 auth_socket 免密连接 → 生成随机密码并改为密码认证
  if mysql -uroot -e "SELECT 1" >/dev/null 2>&1; then
    CFG_MYSQL_ROOT_PASS="$(rand_hex 12)"
    mysql -uroot -e "ALTER USER 'root'@'localhost' IDENTIFIED WITH caching_sha2_password BY '${CFG_MYSQL_ROOT_PASS}'; FLUSH PRIVILEGES;" \
      || die "设置 root 密码失败"

    MYSQL_PWD="$CFG_MYSQL_ROOT_PASS" mysql -uroot 2>/dev/null <<'SQL' || true
DELETE FROM mysql.user WHERE User='';
DELETE FROM mysql.db WHERE Db LIKE 'test%';
DROP DATABASE IF EXISTS test;
FLUSH PRIVILEGES;
SQL

    printf 'MySQL root 密码（随机生成，请妥善保存）：%s\n' "$CFG_MYSQL_ROOT_PASS" > "$pw_file"
    chmod 600 "$pw_file"
    ok "root 密码已设置（随机生成）"
  else
    die "本机 MySQL root 既无法免密连接、也无法用已有密码验证，请检查 ${pw_file} 或手动重置 root 密码"
  fi
}

test_mysql_connection() {
  info "校验 MySQL 连接 ..."
  if [[ "$CFG_MYSQL_MODE" == "local" ]]; then
    mysql -uroot -e "SELECT VERSION();" >/dev/null 2>&1 \
      || MYSQL_PWD="$CFG_MYSQL_ROOT_PASS" mysql -uroot -e "SELECT VERSION();" >/dev/null 2>&1 \
      || die "本机 MySQL 连接失败"
  else
    MYSQL_PWD="$CFG_MYSQL_ROOT_PASS" mysql -h"$CFG_MYSQL_HOST" -P"$CFG_MYSQL_PORT" -u"$CFG_MYSQL_ROOT_USER" -e "SELECT VERSION();" >/dev/null 2>&1 \
      || die "远程 MySQL 连接失败（${CFG_MYSQL_HOST}:${CFG_MYSQL_PORT}）"
  fi
  ok "MySQL 连接正常"
}

#----------------------------------------------------------------------
# 数据库初始化（幂等）
#----------------------------------------------------------------------
backup_existing_db() {
  section "备份已有数据库"
  local bak_dir="$SCRIPT_DIR/backup"
  mkdir -p "$bak_dir"
  local bak_file="$bak_dir/${DB_NAME}-$(date +%Y%m%d-%H%M%S).sql"

  local row_count
  row_count="$(db_exec -N -e "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='${DB_NAME}';" 2>/dev/null || echo 0)"

  if [[ "$row_count" -gt 0 ]]; then
    info "检测到已有库 ${DB_NAME}，执行 mysqldump 备份 ..."
    db_dump --single-transaction --routines --triggers "$DB_NAME" > "$bak_file" 2>/dev/null \
      || { warn "mysqldump 备份失败，继续执行"; }
    [[ -s "$bak_file" ]] && ok "备份完成：$bak_file"
  else
    info "库 ${DB_NAME} 为空或不存在，跳过备份"
  fi
}

init_database() {
  section "初始化数据库"

  # 1. 建库
  db_exec -e "CREATE DATABASE IF NOT EXISTS ${DB_NAME} CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
  ok "数据库 ${DB_NAME} 就绪"

  # 2. 导 schema / data
  [[ -f "$SCRIPT_DIR/schema.sql" ]] || die "缺少 schema.sql"
  db_exec "$DB_NAME" < "$SCRIPT_DIR/schema.sql"
  ok "schema.sql 导入完成"

  # base-data 必须先于 data.sql：旧库需先补新表/新列，种子数据才能安全导入。
  local mig base
  for mig in "$SCRIPT_DIR"/migration/*.sql; do
    [[ -f "$mig" ]] || continue
    base="$(basename "$mig")"
    case "$base" in
      *p1_base_data*)
        info "应用 $base（种子数据前置） ..."
        db_exec "$DB_NAME" < "$mig" || die "$base 应用失败"
        ok "$base 应用完成"
        ;;
    esac
  done

  if [[ -f "$SCRIPT_DIR/data.sql" ]]; then
    db_exec "$DB_NAME" < "$SCRIPT_DIR/data.sql"
    ok "data.sql 导入完成"
  fi

  # 3. migration（逐项幂等判断；base-data 已在 data.sql 前执行）
  for mig in "$SCRIPT_DIR"/migration/*.sql; do
    [[ -f "$mig" ]] || continue
    base="$(basename "$mig")"
    case "$base" in
      *p1_base_data*)
        ok "$base 已在种子数据前应用，跳过"
        ;;
      *p1_lead_unique*)
        if db_exec -N -e "SHOW INDEX FROM ${DB_NAME}.crm_lead WHERE Key_name='uk_lead_active_company';" 2>/dev/null | grep -q uk_lead_active_company; then
          ok "$base 已应用，跳过"
        else
          info "应用 $base ..."
          db_exec "$DB_NAME" < "$mig" 2>/dev/null || warn "$base 应用失败（可能列/索引已存在）"
        fi
        ;;
      *p2_team_scope*)
        if db_exec -N -e "SHOW COLUMNS FROM ${DB_NAME}.sys_user LIKE 'parent_id';" 2>/dev/null | grep -q parent_id; then
          ok "$base 已应用，跳过"
        else
          info "应用 $base ..."
          db_exec "$DB_NAME" < "$mig"
          ok "$base 应用完成"
        fi
        ;;
      *) info "应用 $base ..."; db_exec "$DB_NAME" < "$mig" ;;
    esac
  done

  # 4. 创建业务账号并授权
  db_exec <<SQL
CREATE USER IF NOT EXISTS '${DB_USER}'@'%' IDENTIFIED BY '${CFG_DB_PASS}';
ALTER USER '${DB_USER}'@'%' IDENTIFIED BY '${CFG_DB_PASS}';
GRANT ALL PRIVILEGES ON ${DB_NAME}.* TO '${DB_USER}'@'%';
FLUSH PRIVILEGES;
SQL
  ok "业务账号 ${DB_USER} 创建并授权完成"
}

#----------------------------------------------------------------------
# 应用部署
#----------------------------------------------------------------------
deploy_app() {
  section "部署应用文件"

  [[ -f "$SCRIPT_DIR/hc-crm.jar" ]] || die "缺少预编译产物 hc-crm.jar（请放到脚本同目录）"
  [[ -d "$SCRIPT_DIR/frontend/dist" ]] || die "缺少前端产物 frontend/dist（请放到脚本同目录）"

  mkdir -p "$CFG_APP_DIR"/{logs,uploads}

  info "复制后端 jar ..."
  cp -f "$SCRIPT_DIR/hc-crm.jar" "$CFG_APP_DIR/hc-crm.jar"

  info "复制前端产物 ..."
  mkdir -p "$CFG_APP_DIR/frontend"
  if command -v rsync >/dev/null 2>&1; then
    rsync -a --delete "$SCRIPT_DIR/frontend/dist/" "$CFG_APP_DIR/frontend/"
  else
    cp -rf "$SCRIPT_DIR/frontend/dist/." "$CFG_APP_DIR/frontend/"
  fi

  ok "应用文件部署完成"
}

#----------------------------------------------------------------------
# 自定义企业名称（替换前端品牌名）
#----------------------------------------------------------------------
customize_company() {
  section "自定义企业名称"
  if [[ "$CFG_COMPANY" == "$COMPANY_DEFAULT" ]]; then
    info "企业名称为默认值，无需替换"
    return
  fi

  local target="$CFG_APP_DIR/frontend" f changed=0
  while IFS= read -r f; do
    [[ -n "$f" ]] || continue
    sed -i "s/HC CRM/${CFG_COMPANY//\//\\/}/g" "$f"
    changed=1
  done < <(grep -rl 'HC CRM' "$target" 2>/dev/null)

  if [[ "$changed" -eq 1 ]]; then
    ok "企业名称已替换为：${CFG_COMPANY}"
  else
    warn "未在前端产物中找到品牌名（可能已替换过）"
  fi
}

#----------------------------------------------------------------------
# 生成配置
#----------------------------------------------------------------------
gen_runtime_env() {
  local env_file="$CFG_APP_DIR/runtime.env"
  if [[ -f "$env_file" ]] && grep -q CRM_JWT_SECRET "$env_file"; then
    info "runtime.env 已存在，跳过生成"
    return
  fi
  cat > "$env_file" <<EOF
CRM_JWT_SECRET=$(rand_hex 32)
CRM_MCP_TOKEN=$(rand_hex 24)
CRM_MCP_TOOLS=create_lead,query_customers,update_opportunity_stage,create_follow,sales_statistics
EOF
  chmod 600 "$env_file"
  ok "runtime.env 生成完成"
}

gen_application_yml() {
  local yml="$CFG_APP_DIR/application.yml"
  if [[ -f "$yml" ]]; then
    info "application.yml 已存在，跳过生成"
    return
  fi
  local jdbc_host="$CFG_MYSQL_HOST"
  [[ "$CFG_MYSQL_MODE" == "local" ]] && jdbc_host="127.0.0.1"
  cat > "$yml" <<EOF
server:
  port: 8080
  shutdown: graceful
spring:
  application:
    name: hc-crm
  datasource:
    driver-class-name: com.mysql.cj.jdbc.Driver
    url: jdbc:mysql://${jdbc_host}:${CFG_MYSQL_PORT}/hc_crm?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
    username: ${DB_USER}
    password: ${CFG_DB_PASS}
    hikari:
      maximum-pool-size: 20
      minimum-idle: 2
      connection-timeout: 5000
  data:
    redis:
      host: 127.0.0.1
      port: 6379
      timeout: 3s
  servlet:
    multipart:
      max-file-size: 20MB
      max-request-size: 20MB
  jackson:
    time-zone: Asia/Shanghai
    date-format: yyyy-MM-dd HH:mm:ss
mybatis-plus:
  mapper-locations: classpath:/mapper/*.xml
  configuration:
    map-underscore-to-camel-case: true
    log-impl: org.apache.ibatis.logging.slf4j.Slf4jImpl
  global-config:
    banner: false
    db-config:
      id-type: auto
      logic-delete-field: deleted
      logic-delete-value: 1
      logic-not-delete-value: 0
crm:
  jwt:
    secret: \${CRM_JWT_SECRET}
    expire-hours: 12
  mcp:
    token: \${CRM_MCP_TOKEN}
    enabled-tools: \${CRM_MCP_TOOLS:create_lead,query_customers,update_opportunity_stage,create_follow,sales_statistics}
  upload-dir: \${CRM_UPLOAD_DIR:./uploads}
  webhook-timeout-ms: 5000
logging:
  level:
    com.hc.crm: info
  file:
    name: logs/hc-crm.log
EOF
  chmod 600 "$yml"
  ok "application.yml 生成完成"
}

#----------------------------------------------------------------------
# nginx 配置
#----------------------------------------------------------------------
setup_nginx() {
  section "配置 nginx"
  local conf="/etc/nginx/conf.d/hc-crm.conf"
  cat > "$conf" <<EOF
server {
    listen 80;
    server_name _;
    root ${CFG_APP_DIR}/frontend;
    index index.html;
    client_max_body_size 20m;

    gzip on;
    gzip_types text/plain text/css application/json application/javascript image/svg+xml;

    add_header X-Content-Type-Options nosniff always;
    add_header X-Frame-Options SAMEORIGIN always;
    add_header Referrer-Policy strict-origin-when-cross-origin always;

    location / {
        try_files \$uri \$uri/ /index.html;
    }

    location /api/ {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host \$host;
        proxy_set_header X-Real-IP \$remote_addr;
        proxy_set_header X-Forwarded-For \$proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto \$scheme;
        proxy_connect_timeout 5s;
        proxy_read_timeout 60s;
    }

    location = /mcp {
        proxy_pass http://127.0.0.1:8080;
        proxy_http_version 1.1;
        proxy_set_header Host \$host;
        proxy_set_header Connection "";
        proxy_set_header X-Forwarded-For \$proxy_add_x_forwarded_for;
        proxy_buffering off;
        proxy_cache off;
        proxy_read_timeout 3600s;
    }

    location ~* \.(js|css|png|jpg|jpeg|gif|svg|woff2)\$ {
        expires 7d;
        add_header Cache-Control "public, max-age=604800, immutable";
        try_files \$uri =404;
    }
}
EOF

  rm -f /etc/nginx/sites-enabled/default 2>/dev/null || true
  nginx -t 2>/dev/null && systemctl enable --now nginx >/dev/null 2>&1 && systemctl reload nginx 2>/dev/null || true
  ok "nginx 配置完成"
}

#----------------------------------------------------------------------
# systemd 服务
#----------------------------------------------------------------------
setup_systemd() {
  section "配置 systemd 开机自启"
  local unit="/etc/systemd/system/hc-crm.service"
  if [[ ! -f "$unit" ]]; then
    cat > "$unit" <<EOF
[Unit]
Description=HC CRM Backend Service
After=network.target redis-server.service
Wants=redis-server.service

[Service]
Type=simple
User=root
WorkingDirectory=${CFG_APP_DIR}
EnvironmentFile=${CFG_APP_DIR}/runtime.env
ExecStart=/usr/bin/java -Xms256m -Xmx512m -XX:+UseG1GC -XX:MaxGCPauseMillis=200 -Dfile.encoding=UTF-8 -Duser.timezone=Asia/Shanghai -jar ${CFG_APP_DIR}/hc-crm.jar --spring.config.location=file:${CFG_APP_DIR}/application.yml
SuccessExitStatus=143
Restart=on-failure
RestartSec=5
StandardOutput=append:${CFG_APP_DIR}/logs/hc-crm-console.log
StandardError=append:${CFG_APP_DIR}/logs/hc-crm-console.log

[Install]
WantedBy=multi-user.target
EOF
    systemctl daemon-reload
    ok "hc-crm.service 已创建"
  else
    info "hc-crm.service 已存在，跳过"
  fi

  systemctl enable --now redis-server >/dev/null 2>&1 || true
  systemctl enable --now hc-crm >/dev/null 2>&1 || true
}

#----------------------------------------------------------------------
# 启动与验证
#----------------------------------------------------------------------
start_and_verify() {
  section "启动并验证"
  systemctl restart hc-crm
  info "等待后端启动 ..."

  local i
  for i in $(seq 1 30); do
    if curl -fsS "http://127.0.0.1:8080/api/health" >/dev/null 2>&1; then
      ok "后端健康检查通过：http://127.0.0.1:8080/api/health"
      return 0
    fi
    sleep 2
  done
  warn "后端健康检查未通过，请查看日志：journalctl -u hc-crm -f 或 ${CFG_APP_DIR}/logs/hc-crm-console.log"
  return 1
}

#----------------------------------------------------------------------
# 结尾汇总
#----------------------------------------------------------------------
print_summary() {
  local ip
  ip="$(hostname -I 2>/dev/null | awk '{print $1}')"
  section "安装完成"
  cat <<EOF
${C_BOLD}HC CRM 已部署完成${C_RESET}

  访问入口        ：http://${ip:-<服务器IP>}
  默认账号        ：admin / admin123（登录后请尽快修改）

  应用目录        ：${CFG_APP_DIR}
  数据库          ：${DB_NAME}（业务账号 ${DB_USER}）

EOF
  if [[ "$CFG_MYSQL_MODE" == "local" ]]; then
    local pw_file="$SCRIPT_DIR/mysql_root_password.txt"
    printf '%s\n' "${C_YELLOW}  MySQL root 密码 ：${C_RESET}${CFG_MYSQL_ROOT_PASS} ${C_YELLOW}(见 ${pw_file})${C_RESET}"
    echo
  fi
}

#----------------------------------------------------------------------
# 主流程
#----------------------------------------------------------------------
main() {
  parse_args "$@"
  check_root
  detect_os

  collect_config
  install_deps

  if [[ "$CFG_MYSQL_MODE" == "local" ]]; then
    setup_local_mysql_root
  fi
  test_mysql_connection

  backup_existing_db
  init_database
  deploy_app
  customize_company
  gen_runtime_env
  gen_application_yml
  setup_nginx
  setup_systemd
  start_and_verify
  print_summary
}

main "$@"
