# PulseTel 前后端部署操作手册（中文）

[English version](./DEPLOYMENT.en.md) · [初始化与 GitHub 指南](./INITIALIZATION.md) · [返回 README](../README.md)

本手册覆盖 **本地开发联调** 与 **生产服务器一键部署** 两套完整流程，适用于 Spring Boot 后端 + Vue 3 前端 + MySQL 8 + Redis 7 + MQTT Broker。

---

## 1. 服务器选型建议

PulseTel 全套组件（MySQL + Redis + Mosquitto + Spring Boot + Nginx）**不建议**部署在 1 vCPU / 1 GB 内存的机器上，尤其是该机器还运行着其他服务（如 LLM 推理、Agent 演示）：

| 组件 | 典型内存占用 |
|---|---|
| MySQL 8 | 400–600 MB |
| Redis 7 | 50–120 MB |
| Mosquitto | 10–30 MB |
| Spring Boot JVM | 300–500 MB |
| Vue 3 Nginx | 5–15 MB |

叠加其他常驻服务后 1 GB 内存很容易 OOM，并会影响已有业务。建议：

- **推荐**：使用独立的 **2 vCPU / 4 GB RAM** 云主机，用 Docker Compose 单独部署 PulseTel，与其他项目完全隔离（约 $10–14/月）。
- **零成本验证**：本机跑前后端 + 内置 Moquette Broker，通过 Cloudflare Tunnel / frp 经已有服务器反代对外；缺点是本机需保持开机联网。
- **不推荐**：把数据库迁到 1 GB 服务器，或把多套完整栈挤在同一台小机器上。

---

## 2. 本地开发部署（前后端分离热重载）

### 2.1 前置环境

```bash
java -version      # 需要 Java 21
mvn -version       # 需要 Maven 3.9+
node -v            # 需要 Node.js 20+
npm -v
mysql --version    # MySQL 8
redis-cli --version
```

### 2.2 初始化并准备数据库与 Redis

```bash
# 1) 先运行初始化脚本，生成随机 JWT_SECRET / 演示密码 / 环境文件
./scripts/init.sh          # Windows: scripts\init.bat
```

```sql
CREATE DATABASE IF NOT EXISTS pulsetel_iot
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

`application-local.yml` 默认连接：
- MySQL：`localhost:3306/pulsetel_iot`，用户名 `root`，密码取自 `local.env` 的 `DB_PASSWORD`（初始化时留空，需填写你本机的密码）
- Redis：`localhost:6379`（可在 `local.env` 修改 `REDIS_PORT` / `REDIS_PASSWORD`）
- 内置 MQTT Broker：`0.0.0.0:1883`（Moquette，随后端启动）

若你的本机端口/用户不同，编辑 `local.env`（`DB_URL`、`DB_USERNAME`、`REDIS_HOST`、`REDIS_PORT` 等），无需改动 `application-local.yml`。

### 2.3 启动后端

```bash
./scripts/run-local.sh     # Windows: scripts\run-local.bat（自动加载 local.env）
```

启动成功后应看到：
```
Embedded MQTT broker (Moquette) listening on 0.0.0.0:1883
MQTT backend client connected to tcp://localhost:1883
Subscribed to MQTT topic iot/v1/+/telemetry
Started IotPlatformApplication in ~8s
Simulator started with 5 operational devices
```

`src/main/resources/sql/schema.sql` 会在启动时自动执行，幂等建表并写入演示设备、SIM 卡、告警规则。

### 2.4 启动前端

```bash
cd iot-telecom-backend/frontend
npm install
npm run dev
```

Vite 开发服务器监听 `http://localhost:5173`，并将 `/api/**` 代理到 `http://localhost:8080`（含 SSE 不缓冲配置）。如需更换后端地址，复制 `frontend/.env.example` 为 `frontend/.env` 并设置 `VITE_BACKEND_URL`。

### 2.5 本地验收清单

| 检查项 | 地址 / 操作 | 预期 |
|---|---|---|
| 登录 | http://localhost:5173 → `IOT_DEMO_USERNAME` / `IOT_DEMO_PASSWORD`（见初始化输出） | 进入工作台 |
| 实时流 | 顶栏「实时流已连接」 | 绿点，事件计数增长 |
| 设备台账 | `/devices` | 5 台以上设备，Redis 心跳为「存活」 |
| 遥测曲线 | `/dashboard` | 实时曲线随模拟器更新 |
| 指令闭环 | `/commands` 下发 `POLL` | 约 250ms 后变为 `ACKED` |
| 告警触发 | `/telemetry` 注入 `{"temperature":78.5}` | `/alarms` 出现 CRITICAL 告警，可确认/解决 |
| SIM 计量 | `/sims` | 流量随遥测增长 |
| 接口文档 | http://localhost:8080/swagger-ui.html | Swagger UI 正常 |

---

## 3. 生产部署（Docker Compose 一键启动）

### 3.1 准备服务器

推荐 2C4G 及以上 Linux 服务器（CentOS 9 / Ubuntu 22.04+），安装 Docker 与 Compose 插件：

```bash
# Ubuntu
sudo apt update && sudo apt install -y docker.io docker-compose-plugin
sudo systemctl enable --now docker

# CentOS / RHEL
sudo dnf install -y docker docker-compose-plugin
sudo systemctl enable --now docker
```

开放防火墙端口（初期可临时开放 8081 验证，正式上线只开放 80/443）：

```bash
sudo ufw allow 22/tcp
sudo ufw allow 8081/tcp    # 临时验证
sudo ufw enable
```

### 3.2 获取代码并初始化环境变量

```bash
cd /opt
git clone <your-repo-url> pulsetel
cd pulsetel
./scripts/init.sh
```

初始化脚本会自动生成 `.env`，包含随机 `MYSQL_ROOT_PASSWORD`、`DB_PASSWORD`、`JWT_SECRET`、`IOT_DEMO_PASSWORD`（Docker Compose 未配置这些变量时会直接报错退出，杜绝弱密码上线）。按需调整非敏感项：

```ini
FRONTEND_PORT=8081
IOT_API_AUTH_ENABLED=true
IOT_SIMULATOR_ENABLED=true    # 接入真实设备时改为 false
```

> `.env` 与 `local.env` 均被 `.gitignore` 忽略，不会被提交到仓库。详见 [初始化与 GitHub 指南](./INITIALIZATION.md)。

> 注意：`.env` 中的 `MYSQL_DATABASE` 与 `DB_USERNAME` 会用于首次建库；`schema.sql` 由后端启动时自动执行。数据保存在 `mysql-data` / `redis-data` 卷中，容器重建不会丢失。

### 3.3 构建并启动全部服务

```bash
docker compose up -d --build
```

首次构建会下载基础镜像并编译后端（Maven）与前端（Node），约需 3–8 分钟。查看状态：

```bash
docker compose ps
docker compose logs -f app      # 后端日志
docker compose logs -f web      # 前端 Nginx 日志
```

健康检查：

```bash
curl http://localhost:8081/healthz            # 返回 ok
curl http://localhost:8080/actuator/health    # 返回 {"status":"UP"}
```

浏览器打开 **http://服务器公网IP:8081**，使用 `.env` 中配置的 `admin` / `IOT_DEMO_PASSWORD` 登录。

### 3.4 服务与端口说明

| 容器 | 宿主端口 | 说明 |
|---|---|---|
| `pulsetel-web` | `8081`（可改 `FRONTEND_PORT`） | Nginx 托管 Vue 3 产物；`/api/` 反代至 `app:8080`；`proxy_buffering off` 保证 SSE 实时 |
| `pulsetel-app` | `8080`（可改 `APP_PORT`） | Spring Boot，profile=`docker` |
| `pulsetel-mysql` | `3306` | MySQL 8.4，持久化卷 `mysql-data` |
| `pulsetel-redis` | `6379` | Redis 7 AOF，持久化卷 `redis-data` |
| `pulsetel-mqtt` | `1883` / `9001` | Mosquitto 2.0（MQTT / WebSocket） |

> 生产环境建议在 `.env` 中注释掉 `MYSQL_PORT`、`REDIS_PORT`、`MQTT_PORT`、`APP_PORT` 的宿主机映射（从 `docker-compose.yml` 删除对应 `ports` 行），仅通过 `web` 暴露服务，减少攻击面。

---

## 4. 配置 HTTPS 域名（Caddy 推荐）

Caddy 自动申请并续期 Let's Encrypt 证书，最省事：

```bash
sudo apt install -y caddy
```

编辑 `/etc/caddy/Caddyfile`：

```caddyfile
demo.yourdomain.com {
    reverse_proxy 127.0.0.1:8081
}
```

```bash
sudo systemctl reload caddy
```

此时浏览器访问 **https://demo.yourdomain.com**，前端、REST API 与 SSE 均走同源 HTTPS，无需额外 CORS 配置。

若用 Nginx，站点配置示例：

```nginx
server {
    listen 443 ssl http2;
    server_name demo.yourdomain.com;
    ssl_certificate     /etc/letsencrypt/live/demo.yourdomain.com/fullchain.pem;
    ssl_certificate_key /etc/letsencrypt/live/demo.yourdomain.com/privkey.pem;

    location / {
        proxy_pass http://127.0.0.1:8081;
        proxy_set_header Host $host;
        proxy_set_header X-Forwarded-Proto https;
        proxy_buffering off;          # SSE 必须关闭缓冲
        proxy_read_timeout 3600s;
    }
}
```

---

## 5. 常用运维操作

```bash
# 查看状态 / 重启单个服务
docker compose ps
docker compose restart app
docker compose restart web

# 只重新构建前端（修改了 frontend/ 代码后）
docker compose up -d --build web

# 只重新构建后端（修改了 Java 代码后）
docker compose up -d --build app

# 数据库备份
docker compose exec mysql mysqldump -uroot -p${MYSQL_ROOT_PASSWORD} pulsetel_iot > backup_$(date +%F).sql

# 数据库恢复
docker compose exec -T mysql mysql -uroot -p${MYSQL_ROOT_PASSWORD} pulsetel_iot < backup_2026-12-23.sql

# 停止并清理（保留数据卷）
docker compose down
```

---

## 6. 接入真实设备 / MQTT 调试

1. 将 `.env` 中 `IOT_SIMULATOR_ENABLED=false` 后 `docker compose up -d app`。
2. 设备发布遥测到 `iot/v1/{deviceId}/telemetry`，其中 `deviceId` 需先在「设备台账」注册。
3. 用 `mosquitto_pub` 快速验证：

```bash
docker compose exec mqtt mosquitto_pub -h localhost \
  -t iot/v1/GW-SH-001/telemetry \
  -m '{"metrics":{"temperature":71.2,"humidity":55},"units":{"temperature":"C"},"signalDbm":-72}'
```

4. 如需启用 MQTT 用户名密码与 TLS，编辑 `config/mosquitto.conf`，并在 `.env` 中配置 `MQTT_USERNAME` / `MQTT_PASSWORD`，同时把 `1883` 端口限制为内网或改用 `8883` + TLS。

---

## 7. 常见问题排查

| 现象 | 原因与处理 |
|---|---|
| 前端打开空白或 API 返回 403/502 | 检查 `docker compose ps` 中 `app` 是否 healthy；`docker compose logs -f app` 看 MySQL/Redis 连接 |
| SSE 不更新 | 确认 Nginx 配置含 `proxy_buffering off;`，且浏览器登录 token 有效（EventSource 使用 `?token=` 传 JWT） |
| 启动报 `LettuceConnectionFactory is STOPPING` | Spring 关闭阶段 Redis 先停的连带日志；确认 MySQL/Redis 正常后重新启动即可（当前版本已修复关闭时序） |
| 1883 端口被占用 | 本地已运行其他 MQTT Broker；修改 `application-local.yml` 的 `IOT_EMBEDDED_MQTT_PORT`，或设 `IOT_EMBEDDED_MQTT=false` 指向外部 Broker |
| 修改 `.env` 后不生效 | 执行 `docker compose up -d --force-recreate` 重建容器 |
| 数据想彻底重置 | `docker compose down -v`（**会删除数据库与 Redis 数据卷**），再 `docker compose up -d --build` |

---

## 8. Upwork 客户演示清单

1. 使用 2C4G 独立主机 + HTTPS 域名，避免与客户网络/端口策略冲突。
2. 使用初始化脚本生成的 `IOT_DEMO_PASSWORD` 作为演示密码；演示结束后执行 `./scripts/init.sh --force` 轮换密钥并更新服务。
3. 保持 `IOT_SIMULATOR_ENABLED=true`，让客户打开即可看到实时曲线、告警与指令 ACK。
4. 演示动线：登录 → 总览看板（SSE 实时）→ 设备台账（注册/详情）→ 遥测探索（注入 `temperature: 78.5` 触发告警）→ 告警中心（确认/解决）→ 指令中心（下发 POLL 观察 ACKED）→ SIM 管理（流量计量）。
5. 附上 Swagger UI 地址（`https://域名/swagger-ui.html`）与 GitHub 仓库链接，便于客户评估工程完整度。
