-- H2 本地开发/测试用最小 schema
-- 当前包含 M1 租户表 + M2 登录/RBAC 表 + M3 工单核心表；完整 MySQL 表结构见 docs/sql/schema.sql

DROP TABLE IF EXISTS work_order_command;
DROP TABLE IF EXISTS work_order_dispatch;
DROP TABLE IF EXISTS work_order_attachment;
DROP TABLE IF EXISTS work_order_log;
DROP TABLE IF EXISTS work_order;
DROP TABLE IF EXISTS work_order_seq;
DROP TABLE IF EXISTS equipment;
DROP TABLE IF EXISTS customer;
DROP TABLE IF EXISTS technician;
DROP TABLE IF EXISTS sys_role_menu;
DROP TABLE IF EXISTS sys_user_role;
DROP TABLE IF EXISTS sys_menu;
DROP TABLE IF EXISTS sys_role;
DROP TABLE IF EXISTS sys_login_log;
DROP TABLE IF EXISTS sys_user;
DROP TABLE IF EXISTS sys_tenant;

CREATE TABLE sys_tenant (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    uid VARCHAR(32) NOT NULL,
    tenant_code VARCHAR(32) NOT NULL,
    tenant_name VARCHAR(128) NOT NULL,
    contact_name VARCHAR(64),
    contact_mobile VARCHAR(128),
    status TINYINT NOT NULL DEFAULT 1,
    expire_time TIMESTAMP,
    max_user_count INT NOT NULL DEFAULT 50,
    remark VARCHAR(500),
    create_by VARCHAR(64),
    update_by VARCHAR(64),
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_delete TINYINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX uk_sys_tenant_uid ON sys_tenant (uid);
CREATE UNIQUE INDEX uk_sys_tenant_code ON sys_tenant (tenant_code);

CREATE TABLE sys_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    uid VARCHAR(32) NOT NULL,
    tenant_id VARCHAR(32) NOT NULL DEFAULT '0',
    client_code VARCHAR(32) NOT NULL,
    user_code VARCHAR(32) NOT NULL,
    username VARCHAR(64) NOT NULL,
    password VARCHAR(100) NOT NULL,
    nickname VARCHAR(64) NOT NULL,
    mobile_cipher VARCHAR(128),
    mobile_hash VARCHAR(64),
    email VARCHAR(128),
    avatar VARCHAR(255),
    status TINYINT NOT NULL DEFAULT 1,
    last_login_time TIMESTAMP,
    last_login_ip VARCHAR(64),
    remark VARCHAR(500),
    create_by VARCHAR(64),
    update_by VARCHAR(64),
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_delete TINYINT NOT NULL DEFAULT 0,
    delete_seq BIGINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX uk_sys_user_uid ON sys_user (uid);
CREATE UNIQUE INDEX uk_sys_user_code ON sys_user (user_code);
CREATE UNIQUE INDEX uk_sys_user_tenant_client_username ON sys_user (tenant_id, client_code, username, delete_seq);
CREATE INDEX idx_sys_user_tenant_client_status ON sys_user (tenant_id, client_code, status);

CREATE TABLE sys_role (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    uid VARCHAR(32) NOT NULL,
    tenant_id VARCHAR(32) NOT NULL DEFAULT '0',
    client_code VARCHAR(32) NOT NULL,
    role_code VARCHAR(64) NOT NULL,
    role_name VARCHAR(64) NOT NULL,
    data_scope TINYINT NOT NULL DEFAULT 2,
    status TINYINT NOT NULL DEFAULT 1,
    is_system TINYINT NOT NULL DEFAULT 0,
    remark VARCHAR(500),
    create_by VARCHAR(64),
    update_by VARCHAR(64),
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_delete TINYINT NOT NULL DEFAULT 0,
    delete_seq BIGINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX uk_sys_role_uid ON sys_role (uid);
CREATE UNIQUE INDEX uk_sys_role_tenant_client_code ON sys_role (tenant_id, client_code, role_code, delete_seq);
CREATE INDEX idx_sys_role_tenant_client_status ON sys_role (tenant_id, client_code, status);

CREATE TABLE sys_menu (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    uid VARCHAR(32) NOT NULL,
    client_code VARCHAR(32) NOT NULL,
    parent_id BIGINT NOT NULL DEFAULT 0,
    menu_name VARCHAR(64) NOT NULL,
    menu_type CHAR(1) NOT NULL,
    path VARCHAR(200),
    component VARCHAR(200),
    perms VARCHAR(128),
    icon VARCHAR(64),
    sort INT NOT NULL DEFAULT 0,
    visible TINYINT NOT NULL DEFAULT 1,
    status TINYINT NOT NULL DEFAULT 1,
    is_system TINYINT NOT NULL DEFAULT 0,
    remark VARCHAR(500),
    create_by VARCHAR(64),
    update_by VARCHAR(64),
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_delete TINYINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX uk_sys_menu_uid ON sys_menu (uid);
CREATE UNIQUE INDEX uk_sys_menu_client_perms ON sys_menu (client_code, perms);
CREATE INDEX idx_sys_menu_client_parent_sort ON sys_menu (client_code, parent_id, sort);

CREATE TABLE sys_user_role (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id VARCHAR(32) NOT NULL,
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    create_by VARCHAR(64),
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX uk_sys_user_role ON sys_user_role (tenant_id, user_id, role_id);
CREATE INDEX idx_sys_user_role_role ON sys_user_role (tenant_id, role_id);

CREATE TABLE sys_role_menu (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id VARCHAR(32) NOT NULL,
    role_id BIGINT NOT NULL,
    menu_id BIGINT NOT NULL,
    create_by VARCHAR(64),
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX uk_sys_role_menu ON sys_role_menu (tenant_id, role_id, menu_id);
CREATE INDEX idx_sys_role_menu_menu ON sys_role_menu (menu_id);

CREATE TABLE sys_login_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id VARCHAR(32) NOT NULL DEFAULT '0',
    user_id BIGINT,
    user_code VARCHAR(32),
    client_code VARCHAR(32) NOT NULL,
    login_type VARCHAR(32) NOT NULL DEFAULT 'PASSWORD',
    ip VARCHAR(64),
    user_agent VARCHAR(500),
    status TINYINT NOT NULL DEFAULT 1,
    msg VARCHAR(500),
    login_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_sys_login_log_tenant_time ON sys_login_log (tenant_id, login_time);
CREATE INDEX idx_sys_login_log_user_time ON sys_login_log (user_code, login_time);

-- -------------------------------------------------------------
-- M3 技师
-- -------------------------------------------------------------
CREATE TABLE technician (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    uid VARCHAR(32) NOT NULL,
    tenant_id VARCHAR(32) NOT NULL,
    user_id BIGINT,
    technician_code VARCHAR(32) NOT NULL,
    name VARCHAR(64) NOT NULL,
    mobile_cipher VARCHAR(128),
    mobile_hash VARCHAR(64),
    id_card_cipher VARCHAR(128),
    id_card_hash VARCHAR(64),
    skill_tags VARCHAR(255),
    level TINYINT NOT NULL DEFAULT 1,
    status TINYINT NOT NULL DEFAULT 1,
    current_order_count INT NOT NULL DEFAULT 0,
    max_order_count INT NOT NULL DEFAULT 5,
    rating DECIMAL(3, 2) NOT NULL DEFAULT 5.00,
    entry_time DATE,
    remark VARCHAR(500),
    create_by VARCHAR(64),
    update_by VARCHAR(64),
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_delete TINYINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX uk_technician_uid ON technician (uid);
CREATE UNIQUE INDEX uk_technician_tenant_code ON technician (tenant_id, technician_code);
CREATE UNIQUE INDEX uk_technician_tenant_user ON technician (tenant_id, user_id);
CREATE INDEX idx_technician_tenant_status ON technician (tenant_id, status);
CREATE INDEX idx_technician_mobile_hash ON technician (mobile_hash);
CREATE INDEX idx_technician_user ON technician (user_id);

-- -------------------------------------------------------------
-- M3 客户
-- -------------------------------------------------------------
CREATE TABLE customer (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    uid VARCHAR(32) NOT NULL,
    tenant_id VARCHAR(32) NOT NULL,
    customer_code VARCHAR(32) NOT NULL,
    name VARCHAR(128) NOT NULL,
    contact_name VARCHAR(64),
    contact_mobile_cipher VARCHAR(128),
    contact_mobile_hash VARCHAR(64),
    address VARCHAR(255),
    longitude DECIMAL(10, 6),
    latitude DECIMAL(10, 6),
    customer_level TINYINT NOT NULL DEFAULT 1,
    status TINYINT NOT NULL DEFAULT 1,
    remark VARCHAR(500),
    create_by VARCHAR(64),
    update_by VARCHAR(64),
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_delete TINYINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX uk_customer_uid ON customer (uid);
CREATE UNIQUE INDEX uk_customer_tenant_code ON customer (tenant_id, customer_code);
CREATE INDEX idx_customer_tenant_name ON customer (tenant_id, name);
CREATE INDEX idx_customer_mobile_hash ON customer (contact_mobile_hash);

-- -------------------------------------------------------------
-- M3 设备
-- -------------------------------------------------------------
CREATE TABLE equipment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    uid VARCHAR(32) NOT NULL,
    tenant_id VARCHAR(32) NOT NULL,
    customer_id BIGINT NOT NULL,
    equipment_code VARCHAR(32) NOT NULL,
    equipment_name VARCHAR(128) NOT NULL,
    model VARCHAR(64),
    brand VARCHAR(64),
    install_date DATE,
    warranty_end_date DATE,
    location VARCHAR(255),
    status TINYINT NOT NULL DEFAULT 1,
    remark VARCHAR(500),
    create_by VARCHAR(64),
    update_by VARCHAR(64),
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_delete TINYINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX uk_equipment_uid ON equipment (uid);
CREATE UNIQUE INDEX uk_equipment_tenant_code ON equipment (tenant_id, equipment_code);
CREATE INDEX idx_equipment_tenant_customer ON equipment (tenant_id, customer_id);
CREATE INDEX idx_equipment_tenant_status ON equipment (tenant_id, status);

-- -------------------------------------------------------------
-- M3 工单
-- -------------------------------------------------------------
CREATE TABLE work_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    uid VARCHAR(32) NOT NULL,
    tenant_id VARCHAR(32) NOT NULL,
    order_no VARCHAR(32) NOT NULL,
    customer_id BIGINT NOT NULL,
    equipment_id BIGINT,
    customer_name VARCHAR(128),
    equipment_name VARCHAR(128),
    technician_name VARCHAR(64),
    title VARCHAR(128) NOT NULL,
    description TEXT,
    priority TINYINT NOT NULL DEFAULT 2,
    source TINYINT NOT NULL DEFAULT 1,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    technician_id BIGINT,
    dispatcher_id BIGINT,
    expect_time TIMESTAMP,
    assign_time TIMESTAMP,
    accept_time TIMESTAMP,
    start_time TIMESTAMP,
    finish_time TIMESTAMP,
    confirm_time TIMESTAMP,
    cancel_time TIMESTAMP,
    cancel_reason VARCHAR(500),
    finish_remark VARCHAR(1000),
    timeout_flag TINYINT NOT NULL DEFAULT 0,
    timeout_notify_time TIMESTAMP,
    evaluation_score TINYINT,
    version INT NOT NULL DEFAULT 0,
    remark VARCHAR(500),
    create_by VARCHAR(64),
    update_by VARCHAR(64),
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_delete TINYINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX uk_work_order_uid ON work_order (uid);
CREATE UNIQUE INDEX uk_work_order_tenant_no ON work_order (tenant_id, order_no);
CREATE INDEX idx_work_order_tenant_status ON work_order (tenant_id, status);
CREATE INDEX idx_work_order_tenant_technician_status ON work_order (tenant_id, technician_id, status);
CREATE INDEX idx_work_order_tenant_customer ON work_order (tenant_id, customer_id);
CREATE INDEX idx_work_order_tenant_expect ON work_order (tenant_id, expect_time, status);
CREATE INDEX idx_work_order_tenant_create ON work_order (tenant_id, create_time);

-- -------------------------------------------------------------
-- M3 工单日志/时间线
-- -------------------------------------------------------------
CREATE TABLE work_order_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id VARCHAR(32) NOT NULL,
    order_id BIGINT NOT NULL,
    order_no VARCHAR(32) NOT NULL,
    action VARCHAR(32) NOT NULL,
    from_status VARCHAR(32),
    to_status VARCHAR(32),
    operator_id BIGINT,
    operator_name VARCHAR(64),
    operator_type TINYINT,
    remark VARCHAR(500),
    trace_id VARCHAR(64),
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_work_order_log_tenant_order ON work_order_log (tenant_id, order_id, id);
CREATE INDEX idx_work_order_log_tenant_order_no ON work_order_log (tenant_id, order_no);

-- -------------------------------------------------------------
-- M3 工单附件
-- -------------------------------------------------------------
CREATE TABLE work_order_attachment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    uid VARCHAR(32) NOT NULL,
    tenant_id VARCHAR(32) NOT NULL,
    order_id BIGINT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_key VARCHAR(500) NOT NULL,
    file_type TINYINT NOT NULL DEFAULT 1,
    file_size BIGINT,
    uploader_id BIGINT,
    uploader_type TINYINT,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_delete TINYINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX uk_work_order_attachment_uid ON work_order_attachment (uid);
CREATE INDEX idx_work_order_attachment_tenant_order ON work_order_attachment (tenant_id, order_id);

-- -------------------------------------------------------------
-- M3 派工记录
-- -------------------------------------------------------------
CREATE TABLE work_order_dispatch (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    uid VARCHAR(32) NOT NULL,
    tenant_id VARCHAR(32) NOT NULL,
    order_id BIGINT NOT NULL,
    technician_id BIGINT NOT NULL,
    technician_name VARCHAR(64),
    dispatcher_id BIGINT,
    dispatch_type TINYINT NOT NULL DEFAULT 1,
    status TINYINT NOT NULL DEFAULT 1,
    assign_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    accept_time TIMESTAMP,
    reject_reason VARCHAR(500),
    remark VARCHAR(500),
    create_by VARCHAR(64),
    update_by VARCHAR(64),
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_delete TINYINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX uk_work_order_dispatch_uid ON work_order_dispatch (uid);
CREATE INDEX idx_work_order_dispatch_tenant_order ON work_order_dispatch (tenant_id, order_id);
CREATE INDEX idx_work_order_dispatch_tenant_technician_status
    ON work_order_dispatch (tenant_id, technician_id, status);

-- -------------------------------------------------------------
-- M3 请求幂等
-- -------------------------------------------------------------
CREATE TABLE work_order_command (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id VARCHAR(32) NOT NULL,
    request_id VARCHAR(64) NOT NULL,
    order_id BIGINT,
    command_type VARCHAR(32) NOT NULL,
    status TINYINT NOT NULL DEFAULT 0,
    result_json TEXT,
    error_msg VARCHAR(500),
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX uk_work_order_command_tenant_request ON work_order_command (tenant_id, request_id);
CREATE INDEX idx_work_order_command_tenant_order ON work_order_command (tenant_id, order_id);

-- -------------------------------------------------------------
-- M3 工单号数据库序列，M5 迁移到 Redis
-- -------------------------------------------------------------
CREATE TABLE work_order_seq (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id VARCHAR(32) NOT NULL,
    seq_date DATE NOT NULL,
    current_value INT NOT NULL DEFAULT 0,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX uk_work_order_seq_tenant_date ON work_order_seq (tenant_id, seq_date);
