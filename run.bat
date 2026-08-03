@echo off
REM ============================================================
REM 校园二手交易智能助手 一键启动脚本 (Windows)
REM 顺序：MySQL -> Python AI 服务 -> Java 后端 -> Vue 前端
REM 用法：双击 或 在 cmd 中运行 run.bat
REM ============================================================
chcp 65001 >nul
set ROOT=%~dp0

echo ================================================
echo  校园二手交易智能助手 一键启动
echo ================================================

REM ---------- 1. MySQL ----------
echo [1/4] 检查 MySQL ...
mysqladmin ping -h%MYSQL_HOST% -u%MYSQL_USER% -p%MYSQL_PASSWORD% --silent >nul 2>&1
if errorlevel 1 (
  echo   MySQL 未运行，请先启动 MySQL 服务，然后重试。
  pause
  exit /b 1
)
echo   MySQL 已就绪

mysql -h%MYSQL_HOST% -u%MYSQL_USER% -p%MYSQL_PASSWORD% -e "USE second_hand_trade;" >nul 2>&1
if errorlevel 1 (
  echo   初始化数据库 ...
  mysql -h%MYSQL_HOST% -u%MYSQL_USER% -p%MYSQL_PASSWORD% < "%ROOT%database\schema.sql"
  mysql -h%MYSQL_HOST% -u%MYSQL_USER% -p%MYSQL_PASSWORD% < "%ROOT%database\init_data.sql"
)

REM ---------- 2. Python AI 服务 ----------
echo [2/4] 启动 Python AI 服务 ^(FastAPI :8000^) ...
cd /d "%ROOT%ai-service-python"
if not exist .venv (
  python -m venv .venv
)
call .venv\Scripts\activate.bat
pip install -q -r requirements.txt
start "Trade-AI" cmd /k "cd /d %ROOT%ai-service-python && call .venv\Scripts\activate.bat && uvicorn app:app --host 0.0.0.0 --port 8000"
call .venv\Scripts\deactivate.bat

REM ---------- 3. Java 后端 ----------
echo [3/4] 启动 Java 后端 ^(Spring Boot :8080^) ...
cd /d "%ROOT%backend-java"
set MYSQL_USER=root
set MYSQL_PASSWORD=123456
set PYTHON_URL=http://localhost:8000
start "Trade-Java" cmd /k "cd /d %ROOT%backend-java && mvn spring-boot:run"

REM 等待后端就绪
echo   等待后端启动...
ping 127.0.0.1 -n 5 >nul

REM ---------- 4. Vue 前端 ----------
echo [4/4] 启动 Vue 前端 ^(dev :3000^) ...
cd /d "%ROOT%frontend-vue"
start "Trade-Vue" cmd /k "cd /d %ROOT%frontend-vue && npm run serve"

echo.
echo ================================================
echo  全部服务已启动：
echo    前端页面    http://localhost:3000
echo    Java 后端   http://localhost:8080/api
echo    Python AI   http://localhost:8000
echo ================================================
pause
