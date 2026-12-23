# PulseTel Frontend & Backend Deployment Guide (English)

[中文版本](./DEPLOYMENT.md) · [Initialization & GitHub Guide](./INITIALIZATION.en.md) · [Back to README](../README.en.md)

This guide covers **local development with hot reload** and **one-command production deployment** for the Spring Boot backend, Vue 3 console, MySQL 8, Redis 7 and an MQTT broker.

---

## 1. Server Sizing Recommendation

The full PulseTel stack (MySQL + Redis + Mosquitto + Spring Boot + Nginx) is **not** a good fit for a 1 vCPU / 1 GB RAM machine, especially one already running other workloads such as LLM inference or an Agent demo:

| Component | Typical RAM |
|---|---|
| MySQL 8 | 400–600 MB |
| Redis 7 | 50–120 MB |
| Mosquitto | 10–30 MB |
| Spring Boot JVM | 300–500 MB |
| Vue 3 Nginx | 5–15 MB |

Combined with other resident services, 1 GB will OOM and may break existing workloads. Recommended options:

- **Recommended**: use a separate **2 vCPU / 4 GB RAM** VPS and deploy PulseTel with Docker Compose, fully isolated from other projects (~$10–14/month).
- **Zero-cost validation**: run frontend + backend locally with the embedded Moquette broker and expose via Cloudflare Tunnel / frp through an existing server (requires your PC to stay on).
- **Not recommended**: moving databases onto a 1 GB box, or co-locating multiple full stacks.

---

## 2. Local Development (Separate Frontend & Backend)

### 2.1 Prerequisites

```bash
java -version      # Java 21
mvn -version       # Maven 3.9+
node -v            # Node.js 20+
npm -v
mysql --version    # MySQL 8
redis-cli --version
```

### 2.2 Initialize and Prepare MySQL and Redis

```bash
# 1) Run the init script first: generates random JWT_SECRET / demo password / env files
./scripts/init.sh          # Windows: scripts\init.bat
```

```sql
CREATE DATABASE IF NOT EXISTS pulsetel_iot
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

`application-local.yml` expects by default:
- MySQL: `localhost:3306/pulsetel_iot`, username `root`, password from `DB_PASSWORD` in `local.env` (left blank by init — fill in your own local root password)
- Redis: `localhost:6379` (adjust `REDIS_PORT` / `REDIS_PASSWORD` in `local.env`)
- Embedded MQTT broker: `0.0.0.0:1883` (Moquette, starts with the backend)

If your local ports/username differ, edit `local.env` (`DB_URL`, `DB_USERNAME`, `REDIS_HOST`, `REDIS_PORT`), not `application-local.yml`.

### 2.3 Start the Backend

```bash
./scripts/run-local.sh     # Windows: scripts\run-local.bat (loads local.env automatically)
```

Expected startup lines:
```
Embedded MQTT broker (Moquette) listening on 0.0.0.0:1883
MQTT backend client connected to tcp://localhost:1883
Subscribed to MQTT topic iot/v1/+/telemetry
Started IotPlatformApplication in ~8s
Simulator started with 5 operational devices
```

`src/main/resources/sql/schema.sql` is applied automatically on startup (idempotent DDL + demo seed data).

### 2.4 Start the Frontend

```bash
cd iot-telecom-backend/frontend
npm install
npm run dev
```

Vite listens on `http://localhost:5173` and proxies `/api/**` to `http://localhost:8080` (SSE streaming unbuffered). To point at a different backend, copy `frontend/.env.example` to `frontend/.env` and set `VITE_BACKEND_URL`.

### 2.5 Local Verification Checklist

| Check | URL / Action | Expected |
|---|---|---|
| Login | http://localhost:5173 → `IOT_DEMO_USERNAME` / `IOT_DEMO_PASSWORD` (from init output) | Console opens |
| Realtime stream | Top bar "实时流已连接" | Green dot, event counter increasing |
| Devices | `/devices` | 5+ devices, Redis heartbeat "存活" (alive) |
| Live chart | `/dashboard` | Telemetry curve updates from simulator |
| Command loop | `/commands` → issue `POLL` | Becomes `ACKED` within ~250 ms |
| Alarm trigger | `/telemetry` → inject `{"temperature":78.5}` | CRITICAL alarm appears in `/alarms`; Ack/Resolve work |
| SIM usage | `/sims` | Data usage grows with telemetry |
| Swagger UI | http://localhost:8080/swagger-ui.html | API docs load |

---

## 3. Production Deployment (Docker Compose)

### 3.1 Prepare the Server

Use a 2C4G+ Linux VPS (CentOS 9 / Ubuntu 22.04+):

```bash
# Ubuntu
sudo apt update && sudo apt install -y docker.io docker-compose-plugin
sudo systemctl enable --now docker

# CentOS / RHEL
sudo dnf install -y docker docker-compose-plugin
sudo systemctl enable --now docker
```

Open firewall ports (temporarily expose 8081 for verification; in production only 80/443):

```bash
sudo ufw allow 22/tcp
sudo ufw allow 8081/tcp
sudo ufw enable
```

### 3.2 Fetch Code and Initialize Secrets

```bash
cd /opt
git clone <your-repo-url> pulsetel
cd pulsetel
./scripts/init.sh
```

The init script creates `.env` with random `MYSQL_ROOT_PASSWORD`, `DB_PASSWORD`, `JWT_SECRET` and `IOT_DEMO_PASSWORD`. Docker Compose refuses to start if any of these are unset, so weak default passwords can never reach production. Adjust non-secret settings as needed:

```ini
FRONTEND_PORT=8081
IOT_API_AUTH_ENABLED=true
IOT_SIMULATOR_ENABLED=true    # set false when connecting real devices
```

> `.env` and `local.env` are ignored by `.gitignore` and never committed. See the [Initialization & GitHub Guide](./INITIALIZATION.en.md).

> `schema.sql` is executed automatically by the backend on first startup. MySQL and Redis data persist in the `mysql-data` and `redis-data` volumes across container rebuilds.

### 3.3 Build and Start All Services

```bash
docker compose up -d --build
```

The first build downloads base images and compiles the Maven backend + Node frontend (~3–8 minutes). Check status:

```bash
docker compose ps
docker compose logs -f app      # backend logs
docker compose logs -f web      # frontend Nginx logs
```

Health checks:

```bash
curl http://localhost:8081/healthz            # ok
curl http://localhost:8080/actuator/health    # {"status":"UP"}
```

Open **http://SERVER_PUBLIC_IP:8081** and log in with `admin` / `IOT_DEMO_PASSWORD` from `.env`.

### 3.4 Services and Ports

| Container | Host Port | Purpose |
|---|---|---|
| `pulsetel-web` | `8081` (`FRONTEND_PORT`) | Nginx serving Vue 3 build; `/api/` proxied to `app:8080` with `proxy_buffering off` for SSE |
| `pulsetel-app` | `8080` (`APP_PORT`) | Spring Boot, profile=`docker` |
| `pulsetel-mysql` | `3306` | MySQL 8.4, volume `mysql-data` |
| `pulsetel-redis` | `6379` | Redis 7 AOF, volume `redis-data` |
| `pulsetel-mqtt` | `1883` / `9001` | Mosquitto 2.0 (MQTT / WebSocket) |

> For production hardening, remove the host `ports` mappings for `mysql`, `redis`, `mqtt` and `app` from `docker-compose.yml` so only `web` is reachable from outside.

---

## 4. HTTPS Domain Setup (Caddy Recommended)

Caddy automatically obtains and renews Let's Encrypt certificates:

```bash
sudo apt install -y caddy
```

Edit `/etc/caddy/Caddyfile`:

```caddyfile
demo.yourdomain.com {
    reverse_proxy 127.0.0.1:8081
}
```

```bash
sudo systemctl reload caddy
```

Now browse **https://demo.yourdomain.com**. The frontend, REST API and SSE all share the same HTTPS origin, so no extra CORS configuration is needed.

Nginx alternative:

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
        proxy_buffering off;          # required for SSE
        proxy_read_timeout 3600s;
    }
}
```

---

## 5. Routine Operations

```bash
# Status / restart one service
docker compose ps
docker compose restart app
docker compose restart web

# Rebuild frontend only (after editing frontend/)
docker compose up -d --build web

# Rebuild backend only (after editing Java sources)
docker compose up -d --build app

# Backup MySQL
docker compose exec mysql mysqldump -uroot -p${MYSQL_ROOT_PASSWORD} pulsetel_iot > backup_$(date +%F).sql

# Restore MySQL
docker compose exec -T mysql mysql -uroot -p${MYSQL_ROOT_PASSWORD} pulsetel_iot < backup_2026-12-23.sql

# Stop without deleting data
docker compose down
```

---

## 6. Connecting Real Devices / MQTT Debugging

1. Set `IOT_SIMULATOR_ENABLED=false` in `.env` and run `docker compose up -d app`.
2. Devices publish telemetry to `iot/v1/{deviceId}/telemetry`; the `deviceId` must first be registered in the Device Inventory page.
3. Quick verification with `mosquitto_pub`:

```bash
docker compose exec mqtt mosquitto_pub -h localhost \
  -t iot/v1/GW-SH-001/telemetry \
  -m '{"metrics":{"temperature":71.2,"humidity":55},"units":{"temperature":"C"},"signalDbm":-72}'
```

4. For MQTT authentication/TLS, edit `config/mosquitto.conf`, set `MQTT_USERNAME` / `MQTT_PASSWORD` in `.env`, and restrict port `1883` to internal networks or switch to `8883` + TLS.

---

## 7. Troubleshooting

| Symptom | Cause / Fix |
|---|---|
| Blank page or API 403/502 | Check `docker compose ps` for `app` health; inspect `docker compose logs -f app` for MySQL/Redis connectivity |
| SSE not updating | Ensure Nginx has `proxy_buffering off;`, and that the browser JWT (passed as `?token=` by EventSource) is still valid |
| `LettuceConnectionFactory is STOPPING` on shutdown | Consequential shutdown-order log while Redis stops before MQTT callbacks; current version fixes destroy ordering — restart normally |
| Port 1883 already in use | Another local MQTT broker; change `IOT_EMBEDDED_MQTT_PORT` in `application-local.yml` or set `IOT_EMBEDDED_MQTT=false` |
| `.env` edits not applied | Run `docker compose up -d --force-recreate` |
| Full data reset | `docker compose down -v` (**deletes MySQL and Redis volumes**), then `docker compose up -d --build` |

---

## 8. Upwork Client Demo Checklist

1. Use an isolated 2C4G VPS with an HTTPS domain to avoid client network/port restrictions.
2. Use the `IOT_DEMO_PASSWORD` generated by the init script; after the demo, run `./scripts/init.sh --force` to rotate secrets and update the deployment.
3. Keep `IOT_SIMULATOR_ENABLED=true` so clients immediately see live charts, alarms and command ACKs.
4. Suggested walkthrough: Login → Overview (SSE live) → Devices (register/details) → Telemetry Explorer (inject `temperature: 78.5` to trigger an alarm) → Alarm Center (Ack/Resolve) → Command Center (issue POLL, watch ACKED) → SIM Inventory (data usage).
5. Share the Swagger UI URL (`https://domain/swagger-ui.html`) and repository link so clients can evaluate engineering completeness.
