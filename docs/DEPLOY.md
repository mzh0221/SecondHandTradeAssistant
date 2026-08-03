# 部署文档（DEPLOY.md）

> 从零搭建「校园二手交易智能助手」运行环境：JDK 17+、Python 3.10+、Node 18+、MySQL 8，以及四个服务的启动步骤。

## 一、环境总览

| 组件 | 版本要求 | 端口 | 说明 |
| --- | --- | --- | --- |
| JDK | 17+ | - | 编译运行 Spring Boot 3 后端 |
| Maven | 3.8+ | - | 后端构建（或用 IDE 自带） |
| Python | 3.10+ | - | AI 服务运行环境 |
| Node.js | 18+ | - | Vue3 前端构建运行（自带 npm） |
| MySQL | 8.x | 3306 | 业务数据库 `second_hand_trade` |
| Java 后端 | Spring Boot 3 | 8080 | API 主入口 |
| Python AI 服务 | FastAPI | 8000 | LLM 增强能力 |
| Vue 前端 | Vue3 + Element Plus | 3000 | 用户界面 |

## 二、从零搭建各语言环境

### 2.1 JDK 17+（以 macOS 为例，Windows 可换用 Oracle/华为镜像安装包）

```bash
# macOS: 使用 Homebrew
brew install openjdk@17
sudo ln -sfn /usr/local/opt/openjdk@17/libexec/openjdk.jdk /Library/Java/JavaVirtualMachines/openjdk-17.jdk

# 验证
java -version        # 期望 openjdk version "17.x" 及以上
javac -version
```

### 2.2 Maven 3.8+

```bash
brew install maven
mvn -version
```

### 2.3 Python 3.10+

```bash
# macOS（自带 python3，若版本低于 3.10 请安装）
brew install python@3.10
python3 --version   # 期望 Python 3.10.x 及以上

# Windows: 从 python.org 安装，勾选 "Add to PATH"
```

### 2.4 Node.js 18+（自带 npm）

```bash
# macOS
brew install node@18
node -v             # 期望 v18.x 及以上
npm -v

# Windows: 从 nodejs.org 下载 LTS 安装包
```

### 2.5 MySQL 8

```bash
# macOS
brew install mysql@8.0
brew services start mysql@8.0
mysql -uroot        # 初次免密，随后设置密码：
# ALTER USER 'root'@'localhost' IDENTIFIED BY '你的密码';

# Windows: 下载 MySQL Installer，选择 Server 8.0，配置 root 密码
# 验证
mysql -uroot -p -e "SELECT VERSION();"
```

## 三、初始化数据库

```bash
# 方式 A：命令行导入
mysql -uroot -p < database/schema.sql        # 建库建表（自动创建 second_hand_trade）
mysql -uroot -p < database/init_data.sql     # 导入 ≥30 条商品与种子用户

# 方式 B：或进入 mysql 交互式执行
mysql -uroot -p second_hand_trade -e "source database/schema.sql; source database/init_data.sql;"

# 验证
mysql -uroot -p second_hand_trade -e "SHOW TABLES; SELECT COUNT(*) FROM item;"
# 期望: item/bargain_session/bargain_message/user_log/users 五张表，item 行数 ≥30
```

## 四、启动四个服务（分步）

### 4.1 配置环境变量（参考 docs/.env.example）

```bash
# Java 侧：backend-java/src/main/resources/application.yml 中的 MySQL 账号密码
# Python 侧：终端导出（Windows 用 set 或 PowerShell $env:）
export LLM_BASE_URL=http://localhost:1234/v1   # LM Studio 本地，或云端兼容网关
export LLM_API_KEY=sk-xxxxxxxx                 # 无 Key 时服务仍可运行（走降级）
export LLM_MODEL=qwen2.5-7b-instruct
export PYTHON_URL=http://localhost:8000        # Java PythonAIClient 调用地址
```

### 4.2 启动 Python AI 服务（8000）

```bash
cd ai-service-python
python3 -m venv .venv
source .venv/bin/activate        # Windows: .venv\Scripts\activate
pip install -r requirements.txt
python3 app.py                   # 等价于 uvicorn app:app --host 0.0.0.0 --port 8000

# 健康检查（新终端）
curl http://localhost:8000/health          # => {"status":"ok"}
curl -X POST http://localhost:8000/generate -H "Content-Type: application/json" \
  -d '{"role":"BUYER","context":"卖家报价260元"}'
```

### 4.3 启动 Java 后端（8080）

```bash
cd backend-java
# 先在 application.yml 中核对 datasource 的 url/username/password
mvn clean package -DskipTests      # 或 IDE 直接运行 TradeApplication
mvn spring-boot:run

# 验证
curl http://localhost:8080/api/items?keyword=单车 | head -c 500
```

### 4.4 启动 Vue 前端（3000）

```bash
cd frontend-vue
npm install
npm run serve                     # 开发模式（vue.config.js 已将 /api 代理到 8080）

# 浏览器访问
open http://localhost:3000
```

## 五、一键启动脚本

仓库根目录提供 `run.sh`（macOS/Linux）与 `run.bat`（Windows），逻辑均为：等待 MySQL → 启动 Python → 启动 Java → 启动 Vue。

```bash
# run.sh 关键片段
mysqladmin -uroot -p"$MYSQL_PASSWORD" ping --silent || echo "请先启动 MySQL 并导入 database/*.sql"
cd ai-service-python && source .venv/bin/activate && python3 app.py &
cd ../backend-java && mvn spring-boot:run &
cd ../frontend-vue && npm run serve
```

## 六、常见问题排查

| 现象 | 原因与处理 |
| --- | --- |
| `Communications link failure`（Java） | MySQL 未启动或账号密码错；确认 3306 端口、application.yml 配置 |
| Python 启动报 `ModuleNotFoundError` | 未激活虚拟环境/未安装依赖：`pip install -r requirements.txt` |
| 前端接口 404 | 确认 Java 8080 已启动；检查 vue.config.js 代理指向 |
| `/generate` 返回规则话术 | 属正常降级：未配置 `LLM_API_KEY` 或 LLM 未启动；配置后重启 Python 服务 |
| 端口占用 | `lsof -i :8000`（macOS）/ `netstat -ano | findstr 8000`（Windows），kill 后重启 |
| 中文乱码 | MySQL 建库需 utf8mb4（schema.sql 已指定）；Java JDBC URL 加 `useUnicode=true&characterEncoding=utf8` |
