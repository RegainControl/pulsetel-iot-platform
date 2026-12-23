# PulseTel 项目初始化与 GitHub 上传指南（中文）

[English version](./INITIALIZATION.en.md) · [部署手册](./DEPLOYMENT.md) · [返回 README](../README.md)

本仓库**不包含任何真实 IP、账号或密码**。所有凭据（JWT 签名密钥、MySQL 密码、演示账号密码）均由初始化脚本首次运行时随机生成，并写入被 Git 忽略的本地环境文件。

---

## 1. 运行初始化脚本

### Windows（CMD 或 PowerShell）

```bat
cd D:\path\to\iot-telecom-backend
scripts\init.bat
```

### Linux / macOS / Windows Git Bash

```bash
cd /path/to/iot-telecom-backend
./scripts/init.sh
```

如需**重新生成**全部随机密钥（会覆盖已有 `.env` 与 `local.env`）：

```bat
scripts\init.bat --force
```
```bash
./scripts/init.sh --force
```

脚本会输出本次生成的演示账号密码与密钥，请妥善保存，不要提交到 Git。

### 生成的文件

| 文件 | 用途 | Git 状态 |
|---|---|---|
| `.env` | Docker Compose 环境变量（MySQL / Redis / Mosquitto / 后端 / 前端） | 已忽略 |
| `local.env` | 本地 Spring Boot 开发环境变量 | 已忽略 |
| `frontend/.env` | Vite 开发代理目标 `VITE_BACKEND_URL` | 已忽略 |

> 默认不覆盖已有文件，避免误重置正在使用的密码。只有 `--force` 才会覆盖 `.env` 与 `local.env`。

---

## 2. 本地开发启动

1. 准备本机 MySQL 8 与 Redis（默认 `localhost:3306` / `localhost:6379`），创建数据库：

```sql
CREATE DATABASE IF NOT EXISTS pulsetel_iot
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

2. 编辑 `local.env`，填写**你本机**的 MySQL root 密码：

```ini
DB_PASSWORD=<你本机 MySQL root 密码>
```

如果你的本机 Redis 不在 6379，同步修改 `REDIS_PORT`。

3. 启动后端（脚本会自动加载 `local.env`）：

```bat
scripts\run-local.bat
```
```bash
./scripts/run-local.sh
```

或在 IDEA / Eclipse 中导入 `local.env` 作为环境变量，再以 `local` profile 运行 `IotPlatformApplication`。

4. 启动前端：

```bash
cd frontend
npm install
npm run dev
```

5. 打开 **http://localhost:5173**，使用初始化脚本输出的账号密码登录（默认用户名 `admin`，密码为 `IOT_DEMO_PASSWORD`）。

> 说明：演示管理员账号**不写入 SQL**，而是由后端在运行时根据 `IOT_DEMO_USERNAME` / `IOT_DEMO_PASSWORD` 动态创建（BCrypt 编码），因此修改 `IOT_DEMO_PASSWORD` 后立即生效，SQL 中不会残留任何密码哈希。

---

## 3. Docker Compose 启动

初始化脚本已生成 `.env`，直接执行：

```bash
docker compose up -d --build
```

打开 **http://服务器IP:8081**，使用 `.env` 中的 `IOT_DEMO_USERNAME` / `IOT_DEMO_PASSWORD` 登录。详见 [部署手册](./DEPLOYMENT.md)。

---

## 4. 环境变量说明

| 变量 | 来源 | 说明 |
|---|---|---|
| `MYSQL_ROOT_PASSWORD` | 初始化随机生成 | Docker Compose MySQL root 密码 |
| `DB_PASSWORD` | 初始化随机生成（`.env`）/ 手工填写（`local.env`） | 数据库账号密码 |
| `JWT_SECRET` | 初始化随机生成（64 位十六进制） | JWT HMAC 签名密钥，至少 32 字节 |
| `IOT_DEMO_PASSWORD` | 初始化随机生成（16 位十六进制） | 演示管理员登录密码 |
| `DB_USERNAME` | 模板默认 `pulsetel`（Docker）/ `root`（本地） | 数据库用户名 |
| `IOT_DEMO_USERNAME` | 模板默认 `admin` | 演示管理员用户名 |
| `REDIS_HOST` / `REDIS_PORT` | 模板默认 `localhost:6379` | Redis 连接 |
| `IOT_EMBEDDED_MQTT_PORT` | 模板默认 `1883` | 本地内置 Moquette Broker 端口 |
| `MQTT_BROKER_URL` | 模板默认 `tcp://localhost:1883` | 后端 MQTT 连接地址 |
| `IOT_SIMULATOR_ENABLED` | 模板默认 `true` | 设备模拟器开关，接入真实设备时设 `false` |
| `FRONTEND_PORT` / `APP_PORT` | 模板默认 `8081` / `8080` | 对外端口 |

---

## 5. 上传到 GitHub

### 5.1 提交前安全检查（必做）

```bash
# 1) 确认没有敏感或生成文件被 Git 跟踪
git status --short

# 2) 验证环境文件已被忽略
git check-ignore -v .env local.env frontend/.env

# 3) 全局搜索是否残留常见弱密码/示例密钥（应无输出；下方字符串仅为检测样本，非项目凭据）
grep -RInE "rootroot|admin123|pulsetel_pass|JWT_SECRET:.{0,40}[A-Za-z0-9]{32}" \
  --exclude-dir=.git --exclude-dir=node_modules --exclude-dir=target --exclude-dir=dist .
```

确认 `git status` 中**没有**以下文件：
- `.env`、`local.env`、`frontend/.env`
- `target/`、`frontend/dist/`、`frontend/node_modules/`
- `.idea/`、`.vscode/`、`*.iml`、`*.log`

以上均已写入 `.gitignore`，正常情况下不会出现在待提交列表。

### 5.2 初始化仓库并推送

```bash
git init
git add .
git commit -m "Initial commit: PulseTel IoT/Telecom platform (Spring Boot + Vue 3)"

# 在 GitHub 创建空仓库后（不要勾选 README / .gitignore，避免冲突）
git branch -M main
git remote add origin https://github.com/<your-username>/<your-repo>.git
git push -u origin main
```

### 5.3 如果曾经误提交过密钥

1. **立即轮换**所有已泄露的密码与 `JWT_SECRET`（执行 `scripts/init.sh --force` 并更新部署环境）。
2. 使用 [git-filter-repo](https://github.com/newren/git-filter-repo) 从历史中移除文件后再强推：

```bash
git filter-repo --invert-paths --path .env --path local.env --path frontend/.env
git push --force --all
```

3. 在 GitHub 仓库 Settings → Secrets 中检查并清理相关项。

### 5.4 仓库建议配置

- Description：`IoT / Telecom Operations Platform — Spring Boot 3, MySQL, Redis, MQTT, Vue 3`
- Topics：`spring-boot` `iot` `mqtt` `telecom` `vue3` `redis` `mysql` `docker-compose`
- 添加 License（如 MIT）并保留中英文 README 与部署/初始化文档，便于 Upwork 客户评估。
