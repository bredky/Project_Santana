-- Project Santana: Shared Database Schema
-- Used by BOTH the Remote VM and Local Pi MySQL containers.

CREATE DATABASE IF NOT EXISTS santana;
USE santana;

-- Tuning presets (E Standard, Drop D, Open G, etc.)
CREATE TABLE IF NOT EXISTS preset (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(64)  NOT NULL UNIQUE,
    string_e2  DECIMAL(6,2) NOT NULL,
    string_a   DECIMAL(6,2) NOT NULL,
    string_d   DECIMAL(6,2) NOT NULL,
    string_g   DECIMAL(6,2) NOT NULL,
    string_b   DECIMAL(6,2) NOT NULL,
    string_e4  DECIMAL(6,2) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Logs pushed from the Pi to the cloud via /api/logs/sync
CREATE TABLE IF NOT EXISTS device_log (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    device_id  VARCHAR(64)  NOT NULL,
    message    TEXT         NOT NULL,
    synced     BOOLEAN      DEFAULT FALSE,
    created_at TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
    synced_at  TIMESTAMP    NULL
);

-- Walking Skeleton demo table (SKELETON.md Step 1)
CREATE TABLE IF NOT EXISTS skeleton_log (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    device_id  VARCHAR(64)  NOT NULL,
    message    TEXT         NOT NULL,
    synced     BOOLEAN      DEFAULT FALSE,
    created_at TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
    synced_at  TIMESTAMP    NULL
);
