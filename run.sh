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
if ! mysqladmin ping -h"${MYSQL_HOST:-localhost}" -u"${MYSQL_USER:-root}" -p"${MYSQL_PASSWORD:-123456}" --silent >/dev/null 2>&1; then
  echo "  MySQL 未运行，尝试启动 (brew services start mysql) ..."
  brew services start mysql >/dev/null 2>&1 || { echo "  启动失败，请手动启动 MySQL 后重试"; exit 1; }
  sleep 5
fi
echo "  MySQL 已就绪"

# 初始化数据库（若表不存在）
if ! mysql -h"${MYSQL_HOST:-localhost}" -u"${MYSQL_USER:-root}" -p"${MYSQL_PASSWORD:-123456}" -e "USE second_hand_trade;" 2>/dev/null; then
  echo "  初始化数据库（schema.sql + init_data.sql）..."
  mysql -h"${MYSQL_HOST:-localhost}" -u"${MYSQL_USER:-root}" -p"${MYSQL_PASSWORD:-123456}" < "$ROOT/database/schema.sql"
  mysql -h"${MYSQL_HOST:-localhost}" -u"${MYSQL_USER:-root}" -p"${MYSQL_PASSWORD:-123456}" < "$ROOT/database/init_data.sql"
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
export MYSQL_USER="${MYSQL_USER:-root}"
export MYSQL_PASSWORD="${MYSQL_PASSWORD:-123456}"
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
