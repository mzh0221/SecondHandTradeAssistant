#!/usr/bin/env bash
# ============================================================
# 校园二手交易智能助手 一键启动脚本 (macOS / Linux)
# 顺序：MySQL -> Python AI 服务 -> Java 后端 -> Vue 前端
# 用法：bash run.sh   （首次使用先按 docs/DEPLOY.md 初始化环境与数据库）
# ============================================================
set -e
ROOT="$(cd "$(dirname "$0")" && pwd)"

echo "================================================"
echo " 校园二手交易智能助手 一键启动"
echo "================================================"

# ---------- 1. MySQL ----------
echo "[1/4] 检查 MySQL ..."
DB_HOST="${MYSQL_HOST:-localhost}"
DB_USER="${MYSQL_USER:-root}"
# 本机 MySQL root 密码（按实际环境写死）
DB_PASS="${MYSQL_PASSWORD:-root}"

# 1) 服务器是否在运行（mysqladmin ping 只探测进程存活，不校验密码）
if ! mysqladmin ping -h"$DB_HOST" --silent >/dev/null 2>&1; then
  echo "  MySQL 未运行，尝试启动 ..."
  brew services start mysql >/dev/null 2>&1 || true
  sleep 3
  if ! mysqladmin ping -h"$DB_HOST" --silent >/dev/null 2>&1; then
    /usr/local/mysql/support-files/mysql.server start >/dev/null 2>&1 || true
    sleep 5
  fi
  if ! mysqladmin ping -h"$DB_HOST" --silent >/dev/null 2>&1; then
    echo "  [错误] MySQL 启动失败，请手动启动后重试："
    echo "    Homebrew 安装：brew services start mysql"
    echo "    dmg 安装：sudo /usr/local/mysql/support-files/mysql.server start"
    exit 1
  fi
fi
echo "  MySQL 已就绪"

# 2) 校验数据库账号密码（用真实 SQL 连接，避免 mysqladmin ping 误报"已就绪"）
if ! mysql -h"$DB_HOST" -u"$DB_USER" -p"$DB_PASS" -e "SELECT 1" >/dev/null 2>&1; then
  echo "  [错误] MySQL 账号 ${DB_USER} 连接失败（脚本内默认密码为 ${DB_PASS}）"
  echo "  若本机密码不同，请用环境变量覆盖后重新运行："
  echo "    MYSQL_PASSWORD=你的密码 ./run.sh"
  exit 1
fi

# 3) 初始化数据库（仅当库不存在时执行，可重复运行）
if ! mysql -h"$DB_HOST" -u"$DB_USER" -p"$DB_PASS" -e "USE second_hand_trade;" >/dev/null 2>&1; then
  echo "  初始化数据库（schema.sql + init_data.sql）..."
  mysql -h"$DB_HOST" -u"$DB_USER" -p"$DB_PASS" < "$ROOT/database/schema.sql"
  mysql -h"$DB_HOST" -u"$DB_USER" -p"$DB_PASS" < "$ROOT/database/init_data.sql"
fi

# ---------- 2. Python AI 服务 ----------
echo "[2/4] 启动 Python AI 服务 (FastAPI :8000) ..."
cd "$ROOT/ai-service-python"
python3 -m venv .venv 2>/dev/null || true
# shellcheck disable=SC1091
source .venv/bin/activate
pip install -q -r requirements.txt 2>/dev/null || true
nohup uvicorn app:app --host 0.0.0.0 --port 8000 > /tmp/trade-ai.log 2>&1 &
AI_PID=$!
echo "  AI 服务 PID=$AI_PID (日志: /tmp/trade-ai.log)"
deactivate

# ---------- 3. Java 后端 ----------
echo "[3/4] 启动 Java 后端 (Spring Boot :8080) ..."
cd "$ROOT/backend-java"
export MYSQL_USER="$DB_USER"
export MYSQL_PASSWORD="$DB_PASS"
export PYTHON_URL="${PYTHON_URL:-http://localhost:8000}"
nohup mvn -q spring-boot:run > /tmp/trade-java.log 2>&1 &
JAVA_PID=$!
echo "  Java 后端 PID=$JAVA_PID (日志: /tmp/trade-java.log)"

# 等待后端就绪
echo "  等待后端启动..."
for i in $(seq 1 60); do
  if curl -s "http://localhost:8080/api/items?size=1" >/dev/null 2>&1; then echo "  后端就绪"; break; fi
  sleep 2
done

# ---------- 4. Vue 前端 ----------
echo "[4/4] 启动 Vue 前端 (dev :3000) ..."
cd "$ROOT/frontend-vue"
nohup npm run serve > /tmp/trade-vue.log 2>&1 &
VUE_PID=$!
echo "  Vue 前端 PID=$VUE_PID (日志: /tmp/trade-vue.log)"

echo ""
echo "================================================"
echo " 全部服务已启动："
echo "   前端页面    http://localhost:3000"
echo "   Java 后端   http://localhost:8080/api"
echo "   Python AI   http://localhost:8000"
echo " 停止：kill $AI_PID $JAVA_PID $VUE_PID"
echo "================================================"
