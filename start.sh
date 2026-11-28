#!/usr/bin/env bash
set -euo pipefail

# 后端 jar 启动脚本，默认使用脚本所在目录作为应用目录。
APP_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
JAVA_OPTS="${JAVA_OPTS:--Xms256m -Xmx512m -XX:+UseG1GC -XX:MaxGCPauseMillis=200 -Dfile.encoding=UTF-8 -Duser.timezone=Asia/Shanghai}"
PID_FILE="$APP_DIR/hc-crm.pid"
LOG_FILE="$APP_DIR/logs/hc-crm-console.log"
mkdir -p "$APP_DIR/logs" "$APP_DIR/uploads"

# 可选运行环境文件用于保存目标机独立密钥，文件权限应为 600。
if [[ -f "$APP_DIR/runtime.env" ]]; then
  set -a
  source "$APP_DIR/runtime.env"
  set +a
fi

if [[ -f "$PID_FILE" ]] && kill -0 "$(cat "$PID_FILE")" 2>/dev/null; then
  echo "HC CRM 已运行，PID=$(cat "$PID_FILE")"
  exit 0
fi
if ! command -v java >/dev/null 2>&1; then
  echo "未检测到 Java，请先安装 Java 17"
  exit 1
fi
JAVA_VERSION="$(java -version 2>&1 | awk -F '[\".]' '/version/{print $2; exit}')"
if [[ "$JAVA_VERSION" != "17" ]]; then
  echo "当前 Java 主版本为 $JAVA_VERSION，目标版本为 17"
  exit 1
fi
if [[ -z "${CRM_JWT_SECRET:-}" || -z "${CRM_MCP_TOKEN:-}" || ${#CRM_JWT_SECRET} -lt 32 || ${#CRM_MCP_TOKEN} -lt 24 ]]; then
  echo "CRM_JWT_SECRET 至少 32 字节，CRM_MCP_TOKEN 至少 24 字节，启动前必须设置"
  exit 1
fi

nohup java $JAVA_OPTS -jar "$APP_DIR/hc-crm.jar" \
  --spring.config.location="file:$APP_DIR/application.yml" \
  >> "$LOG_FILE" 2>&1 &
echo $! > "$PID_FILE"
echo "HC CRM 启动中，PID=$(cat "$PID_FILE")"

for _ in {1..30}; do
  if curl -fsS "http://127.0.0.1:8080/api/health" >/dev/null 2>&1; then
    echo "健康检查通过：http://127.0.0.1:8080/api/health"
    exit 0
  fi
  if ! kill -0 "$(cat "$PID_FILE")" 2>/dev/null; then
    echo "进程启动失败，详细日志：$LOG_FILE"
    exit 1
  fi
  sleep 2
done

echo "进程已启动，健康检查暂未通过，请检查数据库、Redis 和运行日志"
exit 1
