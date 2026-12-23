-- PulseTel IoT / Telecom Backend - MySQL 8 schema + demo seed
-- Executed automatically on startup (spring.sql.init.mode=always); idempotent.

CREATE TABLE IF NOT EXISTS app_user (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    username       VARCHAR(64)  NOT NULL UNIQUE,
    password_hash  VARCHAR(255) NOT NULL,
    display_name   VARCHAR(128),
    role           VARCHAR(32)  NOT NULL DEFAULT 'ADMIN',
    enabled        TINYINT(1)   NOT NULL DEFAULT 1,
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS site (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    code        VARCHAR(64)  NOT NULL UNIQUE,
    name        VARCHAR(128) NOT NULL,
    region      VARCHAR(64),
    latitude    DOUBLE,
    longitude   DOUBLE,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sim_card (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    iccid         VARCHAR(32) NOT NULL UNIQUE,
    imsi          VARCHAR(32),
    operator      VARCHAR(64) NOT NULL,
    apn           VARCHAR(64),
    plan_name     VARCHAR(64),
    data_limit_mb BIGINT,
    data_used_mb  BIGINT  NOT NULL DEFAULT 0,
    status        VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
    activated_at  DATETIME,
    created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS device (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    device_id        VARCHAR(64)  NOT NULL UNIQUE,
    name             VARCHAR(128) NOT NULL,
    device_type      VARCHAR(32)  NOT NULL,
    model            VARCHAR(64),
    firmware_version VARCHAR(64),
    site_id          BIGINT,
    sim_id           BIGINT,
    ip_address       VARCHAR(64),
    status           VARCHAR(24)  NOT NULL DEFAULT 'OFFLINE',
    last_seen        DATETIME(3),
    signal_dbm       INT,
    battery_pct      INT,
    metadata_json    TEXT,
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_device_site FOREIGN KEY (site_id) REFERENCES site(id) ON DELETE SET NULL,
    CONSTRAINT fk_device_sim  FOREIGN KEY (sim_id) REFERENCES sim_card(id) ON DELETE SET NULL,
    KEY idx_device_type_status (device_type, status),
    KEY idx_device_site (site_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS telemetry_record (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    device_id     VARCHAR(64)  NOT NULL,
    metric        VARCHAR(64)  NOT NULL,
    metric_value  DOUBLE       NOT NULL,
    unit          VARCHAR(16),
    recorded_at   DATETIME(3)  NOT NULL,
    received_at   DATETIME(3)  NOT NULL,
    quality       VARCHAR(16)  NOT NULL DEFAULT 'GOOD',
    KEY idx_telemetry_device_metric_time (device_id, metric, recorded_at),
    KEY idx_telemetry_device_time (device_id, recorded_at),
    KEY idx_telemetry_recorded_at (recorded_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS alarm_rule (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    name             VARCHAR(128) NOT NULL,
    device_type      VARCHAR(32),
    metric           VARCHAR(64)  NOT NULL,
    operator         VARCHAR(16)  NOT NULL,
    threshold        DOUBLE       NOT NULL,
    severity         VARCHAR(16)  NOT NULL,
    cooldown_seconds INT          NOT NULL DEFAULT 300,
    enabled          TINYINT(1)   NOT NULL DEFAULT 1,
    description      VARCHAR(255),
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS alarm_event (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    rule_id         BIGINT,
    rule_name       VARCHAR(128),
    device_id       VARCHAR(64)  NOT NULL,
    metric          VARCHAR(64)  NOT NULL,
    observed_value  DOUBLE       NOT NULL,
    threshold       DOUBLE       NOT NULL,
    severity        VARCHAR(16)  NOT NULL,
    status          VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
    message         VARCHAR(512),
    triggered_at    DATETIME(3)  NOT NULL,
    acknowledged_by VARCHAR(64),
    acknowledged_at DATETIME(3),
    resolved_at     DATETIME(3),
    KEY idx_alarm_device_status (device_id, status, triggered_at),
    KEY idx_alarm_triggered_at (triggered_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS device_command (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    command_id      VARCHAR(64)  NOT NULL UNIQUE,
    device_id       VARCHAR(64)  NOT NULL,
    command_type    VARCHAR(64)  NOT NULL,
    payload_json    TEXT,
    status          VARCHAR(24)  NOT NULL DEFAULT 'PENDING',
    result_json     TEXT,
    issued_by       VARCHAR(64),
    issued_at       DATETIME(3)  NOT NULL,
    acknowledged_at DATETIME(3),
    KEY idx_command_device_time (device_id, issued_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- Demo seed
-- No credentials are hardcoded here: the demo admin account is created at
-- runtime from IOT_DEMO_USERNAME / IOT_DEMO_PASSWORD (generated by init script).
-- Additional users can be inserted into app_user with a BCrypt password hash.
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO site (id, code, name, region, latitude, longitude) VALUES
(1, 'SITE-SH-01', 'Shanghai Core POP', 'East China', 31.2304, 121.4737),
(2, 'SITE-BJ-02', 'Beijing Edge Node', 'North China', 39.9042, 116.4074),
(3, 'SITE-SZ-03', 'Shenzhen Gateway Hub', 'South China', 22.5431, 114.0579);

INSERT IGNORE INTO sim_card (id, iccid, imsi, operator, apn, plan_name, data_limit_mb, data_used_mb, status, activated_at) VALUES
(1, '8986012345678900001', '460001234567001', 'China Mobile', 'cmnet', 'IoT-500MB', 500, 128, 'ACTIVE', '2026-01-15 09:00:00'),
(2, '8986012345678900002', '460001234567002', 'China Unicom', '3gnet', 'IoT-1GB', 1024, 640, 'ACTIVE', '2026-02-01 10:00:00'),
(3, '8986012345678900003', '460001234567003', 'China Telecom', 'ctnet', 'IoT-2GB', 2048, 1910, 'ACTIVE', '2026-01-20 11:00:00'),
(4, '8986012345678900004', '460001234567004', 'China Mobile', 'cmnet', 'IoT-500MB', 500, 512, 'EXHAUSTED', '2025-11-05 08:00:00'),
(5, '8986012345678900005', '460001234567005', 'China Unicom', '3gnet', 'IoT-1GB', 1024, 77, 'ACTIVE', '2026-03-01 12:00:00'),
(6, '8986012345678900006', '460001234567006', 'China Telecom', 'ctnet', 'IoT-1GB', 1024, 302, 'ACTIVE', '2026-03-10 13:00:00');

INSERT IGNORE INTO device (id, device_id, name, device_type, model, firmware_version, site_id, sim_id, ip_address, status, signal_dbm, battery_pct, metadata_json) VALUES
(1, 'GW-SH-001', 'Shanghai Core Gateway', 'GATEWAY', 'PT-GW200', '2.4.1', 1, 1, '192.0.2.11', 'ONLINE', -71, NULL, '{"uplink":"fiber","vlan":120}'),
(2, 'RTU-SH-002', 'Substation RTU 02', 'RTU', 'PT-RTU100', '1.8.0', 1, 2, '192.0.2.24', 'ONLINE', -84, 92, '{"protocol":"Modbus-TCP"}'),
(3, 'CPE-BJ-003', 'Beijing 5G CPE', 'CPE', 'PT-5GX', '3.1.2', 2, 3, '192.0.2.15', 'ONLINE', -96, NULL, '{"band":"n78","ca":true}'),
(4, 'SEN-BJ-004', 'Cold Chain Sensor 04', 'SENSOR', 'PT-TH20', '1.2.4', 2, 4, '192.0.2.48', 'OFFLINE', -110, 18, '{"location":"warehouse-B"}'),
(5, 'GW-SZ-005', 'Shenzhen Aggregation GW', 'GATEWAY', 'PT-GW200', '2.4.1', 3, 5, '192.0.2.10', 'ONLINE', -68, NULL, '{"uplink":"5G","vlan":300}'),
(6, 'MTR-SZ-006', 'Smart Power Meter 06', 'METER', 'PT-PM300', '2.0.0', 3, 6, '192.0.2.33', 'MAINTENANCE', -88, 76, '{"phase":"3P"}');

INSERT IGNORE INTO alarm_rule (id, name, device_type, metric, operator, threshold, severity, cooldown_seconds, enabled, description) VALUES
(1, 'High Temperature Critical', NULL, 'temperature', 'GT', 65.0, 'CRITICAL', 300, 1, 'Equipment overheat protection'),
(2, 'Low Signal Warning', NULL, 'signal_dbm', 'LT', -100.0, 'WARNING', 600, 1, 'Cellular link quality degradation'),
(3, 'High Voltage Major', 'METER', 'voltage', 'GT', 245.0, 'MAJOR', 300, 1, 'Power grid over-voltage'),
(4, 'Low Battery Minor', 'SENSOR', 'battery_pct', 'LT', 25.0, 'MINOR', 1800, 1, 'Sensor battery replacement needed'),
(5, 'Packet Loss Critical', 'GATEWAY', 'packet_loss', 'GT', 5.0, 'CRITICAL', 300, 1, 'Uplink congestion or radio failure');
