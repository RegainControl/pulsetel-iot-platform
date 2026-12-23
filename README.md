# PulseTel — IoT / Telecom 运维平台（Spring Boot + Vue 3）

[English README](./README.en.md) · [初始化与 GitHub 指南](./docs/INITIALIZATION.md) · [中文部署手册](./docs/DEPLOYMENT.md) · [English Deployment Guide](./docs/DEPLOYMENT.en.md)

面向 Upwork 作品集展示的**全栈 IoT / 电信后台系统**：设备与 SIM 卡台账、MQTT 遥测接入、Redis 实时缓存、规则告警引擎、QoS 1 下行指令，以及一套**独立 Vue 3 前端控制台**（6 个功能页面 + SSE 实时推送）。

开箱即演：本地内置 Moquette MQTT Broker 与设备模拟器，无需真实硬件即可跑通完整链路；生产环境使用 Docker Compose 一键拉起 MySQL 8 + Redis 7 + Mosquitto + Spring Boot + Nginx(Vue 3)。

---

## 系统架构

```mermaid
flowchart LR
  subgraph Fleet["设备侧 / 模拟器"]
    D1["网关 / RTU / CPE / 传感器 / 电表"]
    D2["蜂窝 SIM (ICCID/IMSI)"]
  end
  subgraph Infra["消息与缓存"]
    MQTT["MQTT Broker<br/>Moquette(本地) / Mosquitto(Docker)"]
    REDIS["Redis 7<br/>心跳 TTL · 最新值 · 告警冷却 · Pub/Sub"]
  end
  subgraph Backend["PulseTel Spring Boot 3.3 / Java 21"]
    IN["MQTT 入站监听"]
    TELE["遥测服务<br/>批量入库 + Redis 缓存"]
    ALARM["规则告警引擎"]
    CMD["指令服务<br/>QoS1 下发 + ACK"]
    SSE["SSE 实时广播"]
    API["REST API / JWT / OpenAPI"]
  end
  MYSQL[("MySQL 8<br/>devices · sims · telemetry<br/>alarms · rules · commands")]
  WEB["Vue 3 前端控制台<br/>frontend/ (5173 / Nginx 8081)"]

  D1 -->|"iot/v1/{id}/telemetry"| MQTT
  D1 -->|"iot/v1/{id}/status"| MQTT
  MQTT --> IN --> TELE
  TELE --> MYSQL
  TELE --> REDIS
  TELE --> ALARM --> MYSQL
  ALARM -->|"iot/v1/alarms"| MQTT
  CMD -->|"iot/v1/{id}/command"| MQTT
  MQTT -->|"iot/v1/{id}/command/ack"| IN --> CMD
  REDIS --> SSE --> WEB
  API --> TELE
  API --> CMD
  API --> MYSQL
  WEB -->|"/api/v1/** (Vite 代理 / Nginx 反代)"| API
  WEB -->|"EventSource ?token="| SSE
```

## 技术栈

| 分层 | 技术 |
|---|---|
| 后端运行时 | Java 21、Spring Boot 3.3.5、Spring Security、JWT (JJWT 0.12)、BCrypt |
| 持久化 | MySQL 8、Spring Data JPA / Hibernate（JDBC 批量插入）、带索引的时序表、测试用 H2 |
| 缓存与在线状态 | Redis 7：TTL 心跳、最新值 Hash、100 点环形缓存、SETNX 告警冷却、Pub/Sub 实时扇出 |
| 消息 | Eclipse Paho MQTT v3.1.1（QoS 1）、Moquette 内置 Broker（本地）、Mosquitto（Docker） |
| 前端 | Vue 3、Vite 6、Vue Router 4、Axios、ECharts 5（按需引入）、EventSource(SSE) |
| 接口与运维 | Springdoc OpenAPI 3（Swagger UI）、Actuator、优雅停机、CORS、Docker Compose + Nginx |

## 目录结构

```
iot-telecom-backend/
├── pom.xml                     # 后端 Maven 构建
├── Dockerfile                  # 后端镜像（多阶段构建）
├── docker-compose.yml          # MySQL + Redis + Mosquitto + 后端 + 前端(Nginx)
├── .env.example                # 生产环境变量模板（密码留空，由初始化脚本生成）
├── scripts/
│   ├── init.sh / init.bat      # ★ 首次运行：生成随机密钥与 .env / local.env
│   └── run-local.sh / .bat     # 加载 local.env 并启动本地后端
├── config/
│   ├── mosquitto.conf          # MQTT Broker 配置
│   └── nginx.conf              # 前端静态托管 + /api 反代(含 SSE 不缓冲)
├── src/main/java/com/pulsetel/iot/   # 后端源码（controller/service/mqtt/security/...）
├── src/main/resources/
│   ├── application.yml         # 公共配置 + 环境变量覆盖
│   ├── application-local.yml   # 本地开发（MySQL 3306 / Redis 6379，密码来自环境变量）
│   ├── application-docker.yml  # 容器环境（mysql / redis / mqtt 服务名）
│   └── sql/schema.sql          # 幂等建表 + 演示种子数据（不含账号密码）
├── frontend/                   # ★ 独立 Vue 3 前端工程
│   ├── package.json / vite.config.js / Dockerfile
│   └── src/
│       ├── api/client.js       # Axios 实例、JWT 拦截、统一 API、Toast
│       ├── api/realtime.js     # SSE 事件订阅
│       ├── router/index.js     # 路由与登录守卫
│       ├── layouts/AppLayout.vue
│       ├── components/         # StatusBadge / ModalDialog / ChartBox
│       └── views/              # 登录 + 6 个功能页面
├── docs/INITIALIZATION.md      # 初始化脚本与 GitHub 上传指南（中文）
├── docs/INITIALIZATION.en.md   # Initialization & GitHub guide (English)
├── docs/DEPLOYMENT.md          # 中文部署手册
├── docs/DEPLOYMENT.en.md       # English deployment guide
├── README.md                   # 本文档（中文）
└── README.en.md                # English README
```

## 前端功能页面

| 路由 | 页面 | 可交互功能 |
|---|---|---|
| `/login` | 登录页 | JWT 登录、401 自动跳转；密码由初始化脚本生成 |
| `/dashboard` | 运行总览 | 6 项 KPI、实时遥测曲线（SSE 驱动）、最近告警、24h 指标聚合图 |
| `/devices` | 设备台账 | 状态/类型筛选、搜索、注册设备、详情弹窗（Redis 最新值）、快捷下发指令、删除 |
| `/telemetry` | 遥测探索 | 设备/指标/时间窗选择、历史曲线、明细表、Redis 最新值、注入测试遥测 |
| `/alarms` | 告警中心 | 事件与规则双 Tab、状态筛选、确认/解决、新建规则、启停/删除规则 |
| `/commands` | 指令中心 | 设备筛选、下发 MQTT 指令（POLL/REBOOT/…）、SSE 实时跟踪 SENT→ACKED |
| `/sims` | SIM 卡管理 | ICCID/IMSI/运营商/APN/用量进度条、在线变更 ACTIVE/SUSPENDED/EXHAUSTED |

## 核心能力

1. **设备与站点台账**：GATEWAY/RTU/CPE/SENSOR/ROUTER/METER，固件、IP、信号、电量、Redis TTL 心跳与离线检测。
2. **电信 SIM 管理**：ICCID/IMSI/运营商/APN/套餐流量，每次遥测上报自动累计用量，超额自动置 `EXHAUSTED`。
3. **MQTT 遥测接入**：`iot/v1/{deviceId}/telemetry` → MySQL 批量落库 + Redis 最新值 Hash / 历史环形缓存 + 标准化事件转发 `iot/v1/events/normalized`。
4. **规则告警引擎**：阈值/设备类型/分级/Redis SETNX 冷却防抖，ACK/RESOLVE 闭环，同步发布 `iot/v1/alarms`。
5. **下行指令控制**：REST → QoS 1 MQTT 指令 → 设备 ACK，状态跟踪与超时扫描。
6. **实时推送**：SSE `/api/v1/stream/events` 基于 Redis Pub/Sub，支持多实例扇出；EventSource 通过 `?token=` 传递 JWT。

### MQTT Topic 约定

| 方向 | Topic | Payload |
|---|---|---|
| 设备 → 平台 | `iot/v1/{deviceId}/telemetry` | `{"timestamp":"...","metrics":{"temperature":42.1},"units":{...},"signalDbm":-75}` |
| 设备 → 平台 | `iot/v1/{deviceId}/status` | `{"status":"ONLINE","signalDbm":-75,"firmwareVersion":"2.4.1"}` |
| 平台 → 设备 | `iot/v1/{deviceId}/command` | `{"commandId":"CMD-...","commandType":"REBOOT","payload":{...}}` |
| 设备 → 平台 | `iot/v1/{deviceId}/command/ack` | `{"commandId":"CMD-...","status":"ACKED","result":{...}}` |
| 平台 → 下游 | `iot/v1/alarms` | 序列化 `AlarmEvent` JSON |
| 平台 → 下游 | `iot/v1/events/normalized` | 标准化遥测 JSON（不匹配设备入站订阅） |

## 快速启动（本地开发）

前置条件：**Java 21**、**Maven 3.9+**、**Node.js 20+**、**MySQL 8**、**Redis**。仓库不含任何真实密码，首次使用必须先运行初始化脚本。

```bash
# 1) 初始化：生成随机 JWT_SECRET / 数据库密码 / 演示密码，写入 .env 与 local.env
#    Windows: scripts\init.bat   |   Linux/macOS/Git Bash: ./scripts/init.sh
./scripts/init.sh

# 2) 创建数据库并填写 local.env 中你本机的 DB_PASSWORD（Redis 默认 6379）
mysql -uroot -p -e "CREATE DATABASE IF NOT EXISTS pulsetel_iot DEFAULT CHARACTER SET utf8mb4;"

# 3) 启动后端（自动加载 local.env；内置 Moquette Broker 1883 + 设备模拟器）
./scripts/run-local.sh         # Windows: scripts\run-local.bat

# 4) 另开终端启动前端
cd frontend
npm install
npm run dev
```

- 前端控制台：**http://localhost:5173**（登录 `admin` / 初始化脚本输出的 `IOT_DEMO_PASSWORD`）
- 后端 API 文档：**http://localhost:8080/swagger-ui.html**

`src/main/resources/sql/schema.sql` 在启动时自动执行（幂等建表 + 演示数据，不含账号密码）；演示管理员由 `IOT_DEMO_USERNAME` / `IOT_DEMO_PASSWORD` 在运行时动态创建。内置 Moquette Broker 监听 `1883`，模拟器每 5 秒推送遥测并周期性注入温度/信号尖峰以触发告警。详见 [初始化与 GitHub 指南](./docs/INITIALIZATION.md)。

## 一键部署（Docker Compose）

```bash
./scripts/init.sh         # Windows: scripts\init.bat —— 自动生成 .env 与全部随机密钥
docker compose up -d --build
```

| 服务 | 端口 | 说明 |
|---|---|---|
| `web` | `${FRONTEND_PORT:-8081}` | Nginx 托管 Vue 3 构建产物，并将 `/api/` 反向代理到后端（SSE 不缓冲） |
| `app` | `${APP_PORT:-8080}` | Spring Boot（`docker` profile，对接 Mosquitto） |
| `mysql` | 3306 | MySQL 8.4，数据卷 `mysql-data` |
| `redis` | 6379 | Redis 7 AOF，数据卷 `redis-data` |
| `mqtt` | 1883 / 9001 | Mosquitto 2.0（MQTT + WebSocket） |

浏览器访问 **http://服务器IP:8081**。生产环境建议前置 Caddy/Nginx + Let's Encrypt TLS，并仅开放 80/443；完整步骤见 [docs/DEPLOYMENT.md](./docs/DEPLOYMENT.md)。

## 环境变量

| 变量 | 默认值 | 用途 |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `local` | `local` / `docker` |
| `DB_URL`、`DB_USERNAME`、`DB_PASSWORD` | 见 profile | MySQL JDBC |
| `REDIS_HOST`、`REDIS_PORT`、`REDIS_PASSWORD` | `localhost:6379` / 空 | Redis |
| `MQTT_BROKER_URL` | `tcp://localhost:1883` | MQTT Broker 地址 |
| `IOT_EMBEDDED_MQTT` | `true` | 是否启用内置 Moquette（Docker 下为 false） |
| `IOT_SIMULATOR_ENABLED` | `true` | 是否启用设备模拟器（接入真实设备时设 false） |
| `IOT_API_AUTH_ENABLED` | `true` | API JWT 鉴权开关 |
| `JWT_SECRET` | 初始化脚本生成 | **禁止硬编码，生产必须随机** |
| `IOT_DEMO_PASSWORD` | 初始化脚本生成 | 演示账号密码（不写入 SQL） |
| `FRONTEND_PORT` | `8081` | 前端 Nginx 对外端口 |
| `VITE_BACKEND_URL` | `http://localhost:8080` | 前端开发代理目标（仅 `npm run dev` 使用） |

## API 示例

```bash
set -a; . ./.env; set +a   # 加载初始化生成的账号密码（Linux/Git Bash）
TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d "{\"username\":\"$IOT_DEMO_USERNAME\",\"password\":\"$IOT_DEMO_PASSWORD\"}" | jq -r .data.token)

curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/v1/dashboard/overview
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/v1/devices
curl -H "Authorization: Bearer $TOKEN" 'http://localhost:8080/api/v1/telemetry/GW-SH-001/history?metric=temperature&hours=2&limit=100'

curl -X POST -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"deviceId":"GW-SH-001","commandType":"POLL","payload":{"source":"cli"}}' \
  http://localhost:8080/api/v1/commands
```

也可以用任意 MQTT 客户端模拟真实设备上报：
```bash
mosquitto_pub -h localhost -t iot/v1/GW-SH-001/telemetry \
  -m '{"metrics":{"temperature":71.2,"humidity":55},"units":{"temperature":"C"},"signalDbm":-72}'
```

## 测试

```bash
mvn test                              # 后端单元测试（7/7）
cd frontend && npm run build          # 前端生产构建
```
