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

-- Registered users for marketplace / auth
CREATE TABLE IF NOT EXISTS users (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(64)  NOT NULL UNIQUE,
    email         VARCHAR(128) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    created_at    TIMESTAMP    DEFAULT CURRENT_TIMESTAMP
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

-- Device IP registration (Pi announces its IP on boot)
CREATE TABLE IF NOT EXISTS device_info (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    hostname      VARCHAR(64)  NOT NULL UNIQUE,
    ip            VARCHAR(45)  NOT NULL,
    port          INT          NOT NULL DEFAULT 8081,
    registered_at TIMESTAMP    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- Seed Data: Standard tuning presets
INSERT INTO preset (name, string_e2, string_a, string_d, string_g, string_b, string_e4)
VALUES
  ('E Standard', 82.41, 110.00, 146.83, 196.00, 246.94, 329.63),
  ('Drop D',     73.42, 110.00, 146.83, 196.00, 246.94, 329.63)
ON DUPLICATE KEY UPDATE
  string_e2=VALUES(string_e2),
  string_a=VALUES(string_a),
  string_d=VALUES(string_d),
  string_g=VALUES(string_g),
  string_b=VALUES(string_b),
  string_e4=VALUES(string_e4);
