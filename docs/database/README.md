# Fixguild · 匠盟 · 数据库 ER 图谱与表关系全景

> 自动生成时间：`2026-12-08 10:19` · 覆盖 **26 张表（已落地 M1–M3：16 张 / 规划 M4–M7：10 张） / 382 个字段 / 72 个索引 / 29 条业务与协同关联 + 22 条租户归属**。
>
> 💡 **交互式探索**：在浏览器直接打开离线 ER 图谱 **[er-diagram.html](er-diagram.html)**，支持 6 大业务场景一键聚焦、关键/全量字段切换、点击表高亮上下游与关联列、表/字段/Entity 搜索、自由拖拽以及 DDL/H2/Entity 一致性体检。
>
> 🔗 **配套架构图谱**：查看代码模块、请求链路与类调用关系，请前往 **[架构与依赖图谱](../architecture/README.md)**（[dependency-graph.html](../architecture/dependency-graph.html)）。
>
> 🔄 **随迭代一键刷新**：修改 `docs/sql/schema.sql`、`h2-schema.sql` 或 Java Entity 后，在仓库根目录执行：
> ```powershell
> node scripts/db-graph/generate.mjs
> ```

## 0. 数据库规模与统一设计约定

| 维度 | 统计 / 约定说明 |
|---|---|
| **全量表规模** | **26 张表**（已落地 H2 + Java Entity **16 张**，M4–M7 DDL 规划 **10 张**） |
| **多租户模型** | 全局共享表 **4 张**（无 `tenant_id`）；业务租户表 **22 张**（`tenant_id` 存 `sys_tenant.tenant_code`，平台数据统一 `'0'`） |
| **主键与对外 ID** | 内部关联统一用自增 `id (BIGINT UNSIGNED)`；对外接口统一暴露 `uid (VARCHAR(32))` 或 `order_no`，不暴露自增主键 |
| **关联约束策略** | **不使用数据库物理外键**，全部逻辑外键由应用层事务、业务校验与多租户上下文保证 |
| **删除与唯一键释放** | 主业务表统一 `is_delete = 0/1` 逻辑删除；`sys_user` / `sys_role` 引入 `delete_seq`（删除时置为 `id`）释放唯一编码；日志/关联/幂等表物理删除或仅追加 |
| **安全与并发控制** | 手机号/身份证采用 `*_cipher`（SM4 密文）+ `*_hash`（等值检索哈希）双列；`work_order` 含乐观锁 `version` 与高频查询冗余快照名 |
| **一致性体检现状** | 已对齐 **14 张** · 存在差异提醒 **2 张** · 规划待开发 **10 张**（详见 [§5 一致性体检](#5-mysql-ddl--h2-ddl--java-entity-一致性体检报告)） |

---

## 1. 核心业务主干 ER 全景（跨域总览）

> 为避免 22 条 `tenant_id` 连线形成蜘蛛网，下图展示**核心业务主外键关系**（`core` 实线 + 关键跨模块引用），完整 26 表交互视图请打开 [er-diagram.html](er-diagram.html)。

```mermaid
erDiagram
    sys_user ||--o{ sys_user_role : "用户拥有角色 (id->user_id)"
    sys_role ||--o{ sys_user_role : "角色分配给用户 (id->role_id)"
    sys_role ||--o{ sys_role_menu : "角色拥有菜单授权 (id->role_id)"
    sys_menu ||--o{ sys_role_menu : "菜单授权给角色 (id->menu_id)"
    sys_menu |o--o{ sys_menu : "父子菜单树（自引用） (id->parent_id)"
    sys_user ||--o| technician : "绑定技师档案 (id->user_id)"
    customer ||--o{ equipment : "客户拥有设备 (id->customer_id)"
    customer ||--o{ work_order : "客户发起/关联工单 (id->customer_id)"
    equipment |o--o{ work_order : "报修关联设备（可选） (id->equipment_id)"
    technician |o--o{ work_order : "当前指派技师 (id->technician_id)"
    work_order ||--o{ work_order_dispatch : "工单派工历史 (id->order_id)"
    technician ||--o{ work_order_dispatch : "被派单技师 (id->technician_id)"
    work_order ||--o{ work_order_log : "工单状态时间线 (id->order_id)"
    work_order ||--o{ work_order_attachment : "工单附件 (id->order_id)"
    work_order |o--o{ work_order_command : "工单请求幂等记录 (id->order_id)"
    work_order ||--o| work_order_evaluation : "工单满意度评价 (id->order_id)"
    sys_dict_type ||--o{ sys_dict_data : "字典类型包含字典项 (dict_type->dict_type)"
```

---

## 2. 分业务域详细 ER 图与表清册

### ① 租户与 RBAC 账号域（7 张表 · 已落地 7 张）

> 多租户主体、平台/租户/技师三端统一账号体系、RBAC 角色菜单授权及登录审计日志（M1/M2 已全部落地）

```mermaid
erDiagram
    sys_tenant {
        bigint id PK "主键"
        varchar uid UK "业务ID"
        varchar tenant_code UK "租户编码，业务表的 tenant_id 存这个值"
        varchar tenant_name "租户名称"
        tinyint status "状态：1启用 0停用"
        datetime expire_time "到期时间"
        int max_user_count "最大用户数"
    }
    sys_user {
        bigint id PK "主键"
        varchar uid UK "业务ID"
        varchar tenant_id "租户编码，平台为0"
        varchar client_code "端：platform/tenant/technician"
        varchar user_code UK "用户编码，Sa-Token loginId"
        varchar username "登录名"
        varchar nickname "昵称/姓名"
        tinyint status "状态：1启用 0停用"
        bigint delete_seq "删除序号：0未删除，删除时置为id以释放唯一编码"
    }
    sys_role {
        bigint id PK "主键"
        varchar uid UK "业务ID"
        varchar tenant_id "租户编码，平台为0"
        varchar client_code "端：platform/tenant/technician"
        varchar role_code "角色编码"
        varchar role_name "角色名称"
        tinyint data_scope "数据范围：1全部 2本租户 3本人 4本客户"
        tinyint status "状态：1启用 0停用"
        tinyint is_system "是否系统内置"
        bigint delete_seq "删除序号：0未删除，删除时置为id以释放唯一编码"
    }
    sys_menu {
        bigint id PK "主键"
        varchar uid UK "业务ID"
        varchar client_code "端：platform/tenant/technician"
        bigint parent_id FK "父菜单ID，0为根"
        varchar menu_name "菜单名称"
        char menu_type "M目录 C菜单 F按钮"
        varchar perms "权限标识，如 tenant:work-order:assign"
        int sort "排序"
        tinyint status "状态：1启用 0停用"
    }
    sys_user_role {
        bigint id PK "主键"
        varchar tenant_id "租户编码"
        bigint user_id FK "用户ID"
        bigint role_id FK "角色ID"
    }
    sys_role_menu {
        bigint id PK "主键"
        varchar tenant_id "租户编码"
        bigint role_id FK "角色ID"
        bigint menu_id FK "菜单ID"
    }
    sys_login_log {
        bigint id PK "主键"
        varchar tenant_id "租户编码"
        bigint user_id FK "用户ID"
        varchar user_code "用户编码"
        varchar client_code "端"
        varchar login_type "登录方式：PASSWORD/SMS"
        tinyint status "1成功 0失败"
        datetime login_time "登录时间"
    }
    sys_user ||--o{ sys_user_role : "用户拥有角色 [user_id]"
    sys_role ||--o{ sys_user_role : "角色分配给用户 [role_id]"
    sys_role ||--o{ sys_role_menu : "角色拥有菜单授权 [role_id]"
    sys_menu ||--o{ sys_role_menu : "菜单授权给角色 [menu_id]"
    sys_menu |o--o{ sys_menu : "父子菜单树（自引用） [parent_id]"
    sys_user ||--o| technician : "绑定技师档案 [user_id]"
    sys_user |o..o{ sys_login_log : "登录账号审计 [user_id]"
```

| 表名 | 中文名 | 阶段 | 落地状态 | 多租户隔离 | 字段/索引 | Java Entity | 核心职责 |
|---|---|---|---|---|---:|---|---|
| [sys_tenant](../sql/schema.sql#L21-L41) | 租户 | `M1` (P1) | ✅ 已落地 | 全局共享表 | 15 / 3 | [SysTenantEntity](../../account/src/main/java/com/fixguild/account/entity/SysTenantEntity.java) | 多租户根表：以 tenant_code（如 T0001）作为其余 22 张业务表 tenant_id 的逻辑外键目标；平台级数据约定 tenant_id='0' |
| [sys_user](../sql/schema.sql#L47-L76) | 用户 | `M2` (P1) | ✅ 已落地 | MyBatis-Flex 自动隔离 | 22 / 5 | [SysUserEntity](../../account/src/main/java/com/fixguild/account/entity/SysUserEntity.java) | 三端统一登录账号表：通过 tenant_id + client_code（platform/tenant/technician）区分端，user_code 作为 Sa-Token loginId |
| [sys_role](../sql/schema.sql#L81-L102) | 角色 | `M2` (P1) | ✅ 已落地 | MyBatis-Flex 自动隔离 | 16 / 3 | [SysRoleEntity](../../account/src/main/java/com/fixguild/account/entity/SysRoleEntity.java) | 角色表：按租户与 client_code 隔离，通过 data_scope 定义 4 级数据权限（1全部/2本租户/3本人/4本客户） |
| [sys_menu](../sql/schema.sql#L108-L133) | 菜单/权限 | `M2` (P1) | ✅ 已落地 | 全局共享表 | 20 / 3 | [SysMenuEntity](../../account/src/main/java/com/fixguild/account/entity/SysMenuEntity.java) | 全局菜单与权限码树表：无 tenant_id，按 client_code 区分三端，通过 parent_id 自引用构成 M目录/C菜单/F按钮树 |
| [sys_user_role](../sql/schema.sql#L138-L148) | 用户角色 | `M2` (P1) | ✅ 已落地 | MyBatis-Flex 自动隔离 | 6 / 2 | [SysUserRoleEntity](../../account/src/main/java/com/fixguild/account/entity/SysUserRoleEntity.java) | 用户-角色多对多关联表，支持租户内物理删除与重建绑定 |
| [sys_role_menu](../sql/schema.sql#L153-L163) | 角色菜单 | `M2` (P1) | ✅ 已落地 | MyBatis-Flex 自动隔离 | 6 / 2 | [SysRoleMenuEntity](../../account/src/main/java/com/fixguild/account/entity/SysRoleMenuEntity.java) | 角色-菜单/权限多对多授权关联表，连接租户级 sys_role 与全局 sys_menu |
| [sys_login_log](../sql/schema.sql#L235-L250) | 登录日志 | `M2` (P1) | ✅ 已落地 | 显式写入 tenant_id（无自动拦截） | 11 / 2 | [SysLoginLogEntity](../../account/src/main/java/com/fixguild/account/entity/SysLoginLogEntity.java) | 三端登录结果审计日志（独立事务落库，记录成功/失败原因、IP 与 User-Agent） |

### ② 维保基础档案域（3 张表 · 已落地 3 张）

> 客户档案、客户名下维保设备与绑定登录账号的技师能力/负载档案（M3 已落地 Entity/Mapper/基础管理）

```mermaid
erDiagram
    technician {
        bigint id PK "主键"
        varchar uid UK "业务ID"
        varchar tenant_id "租户编码"
        bigint user_id FK "关联 sys_user.id"
        varchar technician_code "技师编码"
        varchar name "姓名"
        tinyint status "1可接单 2忙碌 3休息 4停用"
        int current_order_count "当前工单数"
        int max_order_count "最大并行工单数"
        decimal rating "评分"
    }
    customer {
        bigint id PK "主键"
        varchar uid UK "业务ID"
        varchar tenant_id "租户编码"
        varchar customer_code "客户编码"
        varchar name "客户名称"
        varchar contact_name "联系人"
        tinyint customer_level "客户等级"
        tinyint status "状态：1正常 0停用"
    }
    equipment {
        bigint id PK "主键"
        varchar uid UK "业务ID"
        varchar tenant_id "租户编码"
        bigint customer_id FK "客户ID"
        varchar equipment_code "设备编码"
        varchar equipment_name "设备名称"
        varchar brand "品牌"
        date warranty_end_date "保修截止日期"
        tinyint status "1正常 2维修中 3报废"
    }
    sys_user ||--o| technician : "绑定技师档案 [user_id]"
    customer ||--o{ equipment : "客户拥有设备 [customer_id]"
    customer ||--o{ work_order : "客户发起/关联工单 [customer_id]"
    equipment |o--o{ work_order : "报修关联设备（可选） [equipment_id]"
    technician |o--o{ work_order : "当前指派技师 [technician_id]"
    technician ||--o{ work_order_dispatch : "被派单技师 [technician_id]"
```

| 表名 | 中文名 | 阶段 | 落地状态 | 多租户隔离 | 字段/索引 | Java Entity | 核心职责 |
|---|---|---|---|---|---:|---|---|
| [technician](../sql/schema.sql#L283-L314) | 技师 | `M3` (P1) | ✅ 已落地 | MyBatis-Flex 自动隔离 | 23 / 6 | [TechnicianEntity](../../core/src/main/java/com/fixguild/core/entity/TechnicianEntity.java) | 维保技师档案表：1:0..1 关联技师端 sys_user，记录技能标签、等级、接单状态及并发工单负载上限 |
| [customer](../sql/schema.sql#L319-L344) | 客户 | `M3` (P1) | ✅ 已落地 | MyBatis-Flex 自动隔离 | 19 / 4 | [CustomerEntity](../../core/src/main/java/com/fixguild/core/entity/CustomerEntity.java) | 维保客户档案表：维护客户编码、联系人加密手机号、经纬度坐标与客户等级 |
| [equipment](../sql/schema.sql#L349-L373) | 设备 | `M3` (P1) | ✅ 已落地 | MyBatis-Flex 自动隔离 | 18 / 4 | [EquipmentEntity](../../core/src/main/java/com/fixguild/core/entity/EquipmentEntity.java) | 客户设备台账表：归属于具体 customer，记录型号、品牌、安装/过保日期与运行状态 |

### ③ 工单核心与幂等域（7 张表 · 已落地 6 张）

> 工单主表、派工历史、时间线日志、附件、写命令幂等、工单号日序列与满意度评价（M3 落地 6 张，M7 规划 1 张）

```mermaid
erDiagram
    work_order {
        bigint id PK "主键"
        varchar uid UK "业务ID"
        varchar tenant_id "租户编码"
        varchar order_no "工单号"
        bigint customer_id FK "客户ID"
        bigint equipment_id FK "设备ID"
        tinyint priority "1低 2普通 3高 4紧急"
        varchar status "状态"
        bigint technician_id FK "技师ID"
        bigint dispatcher_id FK "派单人ID"
        datetime expect_time "期望上门时间"
        tinyint timeout_flag "是否已超时提醒：0否 1是"
        int version "乐观锁版本"
    }
    work_order_log {
        bigint id PK "主键"
        varchar tenant_id "租户编码"
        bigint order_id FK "工单ID"
        varchar order_no "工单号"
        varchar action "动作：CREATE/ASSIGN/ACCEPT/REJECT/START/COMPLETE/CONFIRM/CANCEL/REOPEN"
        varchar from_status "原状态"
        varchar to_status "新状态"
        bigint operator_id "操作人ID"
        tinyint operator_type "1平台 2租户 3技师 4系统 5客户"
        varchar trace_id "链路ID"
    }
    work_order_attachment {
        bigint id PK "主键"
        varchar uid UK "业务ID"
        varchar tenant_id "租户编码"
        bigint order_id FK "工单ID"
        varchar file_name "文件名"
        varchar file_key "对象存储 key"
        tinyint file_type "1图片 2视频 3PDF 9其他"
        bigint uploader_id "上传人ID"
        tinyint uploader_type "1平台 2租户 3技师 5客户"
    }
    work_order_dispatch {
        bigint id PK "主键"
        varchar uid UK "业务ID"
        varchar tenant_id "租户编码"
        bigint order_id FK "工单ID"
        bigint technician_id FK "技师ID"
        bigint dispatcher_id FK "派单人ID"
        tinyint dispatch_type "1手动 2自动"
        tinyint status "1待接单 2已接单 3已拒绝 4已取消"
        datetime assign_time "派单时间"
        datetime accept_time "接单时间"
    }
    work_order_evaluation {
        bigint id PK "主键"
        varchar uid UK "业务ID"
        varchar tenant_id "租户编码"
        bigint order_id FK "工单ID"
        tinyint score "评分 1-5"
        bigint evaluator_id "评价人ID"
        tinyint evaluator_type "2租户 5客户"
    }
    work_order_command {
        bigint id PK "主键"
        varchar tenant_id "租户编码"
        varchar request_id "请求幂等ID"
        bigint order_id FK "工单ID"
        varchar command_type "命令类型：CREATE/ASSIGN/ACCEPT/COMPLETE..."
        tinyint status "0处理中 1成功 2失败"
        json result_json "结果快照"
    }
    work_order_seq {
        bigint id PK "主键"
        varchar tenant_id "租户编码"
        date seq_date "序列日期"
        int current_value "当前序号"
        datetime update_time "更新时间"
    }
    customer ||--o{ work_order : "客户发起/关联工单 [customer_id]"
    equipment |o--o{ work_order : "报修关联设备（可选） [equipment_id]"
    technician |o--o{ work_order : "当前指派技师 [technician_id]"
    work_order ||--o{ work_order_dispatch : "工单派工历史 [order_id]"
    technician ||--o{ work_order_dispatch : "被派单技师 [technician_id]"
    work_order ||--o{ work_order_log : "工单状态时间线 [order_id]"
    work_order ||--o{ work_order_attachment : "工单附件 [order_id]"
    work_order |o--o{ work_order_command : "工单请求幂等记录 [order_id]"
    work_order ||--o| work_order_evaluation : "工单满意度评价 [order_id]"
    work_order_seq ||..o{ work_order : "按日发号生成工单号 [order_no]"
```

| 表名 | 中文名 | 阶段 | 落地状态 | 多租户隔离 | 字段/索引 | Java Entity | 核心职责 |
|---|---|---|---|---|---:|---|---|
| [work_order](../sql/schema.sql#L378-L422) | 工单 | `M3` (P1) | ✅ 已落地 | MyBatis-Flex 自动隔离 | 35 / 7 | [WorkOrderEntity](../../core/src/main/java/com/fixguild/core/entity/WorkOrderEntity.java) | 全系统核心枢纽表：承载工单主数据、状态机（PENDING → ASSIGNED → ACCEPTED → IN_PROGRESS → COMPLETED → CLOSED / CANCELED）、时间节点、SLA 超时与乐观锁 version |
| [work_order_log](../sql/schema.sql#L427-L444) | 工单日志 | `M3` (P1) | ✅ 已落地 | MyBatis-Flex 自动隔离 | 13 / 2 | [WorkOrderLogEntity](../../core/src/main/java/com/fixguild/core/entity/WorkOrderLogEntity.java) | 工单状态变更时间线表：每次状态机流转（CREATE/ASSIGN/ACCEPT/REJECT/START/COMPLETE/CONFIRM/CANCEL/REOPEN）强制追加一条日志 |
| [work_order_attachment](../sql/schema.sql#L449-L465) | 工单附件 | `M3` (P1) | ✅ 已落地 | MyBatis-Flex 自动隔离 | 12 / 2 | [WorkOrderAttachmentEntity](../../core/src/main/java/com/fixguild/core/entity/WorkOrderAttachmentEntity.java) | 工单附件元数据表：保存图片/视频/PDF 在 MinIO 中的 file_key、大小及上传人信息 |
| [work_order_dispatch](../sql/schema.sql#L470-L493) | 派工记录 | `M3` (P1) | ✅ 已落地 | MyBatis-Flex 自动隔离 | 18 / 3 | [WorkOrderDispatchEntity](../../core/src/main/java/com/fixguild/core/entity/WorkOrderDispatchEntity.java) | 工单派工历史表：记录每一次手动/自动派单、接单、拒单（含拒单原因）与取消记录，支持同一工单多次重派 |
| [work_order_evaluation](../sql/schema.sql#L498-L512) | 工单评价 | `M7` (P2) | ⬜ 规划中 | 规划·租户隔离 | 10 / 2 | — | 工单满意度评价表（二期扩展）：一单至多一条评价（uk_tenant_order），评价分值同步冗余回写 work_order.evaluation_score |
| [work_order_command](../sql/schema.sql#L517-L531) | 请求幂等记录 | `M3` (P1) | ✅ 已落地 | MyBatis-Flex 自动隔离 | 10 / 2 | [WorkOrderCommandEntity](../../core/src/main/java/com/fixguild/core/entity/WorkOrderCommandEntity.java) | 工单写命令请求幂等表：通过唯一键 (tenant_id, request_id) 拦截重复建单、重复派单与重复完工提交，并缓存结果快照 |
| [work_order_seq](../sql/schema.sql#L536-L544) | 工单号序列 | `M3` (P1) | ✅ 已落地 | MyBatis-Flex 自动隔离 | 5 / 1 | [WorkOrderSeqEntity](../../core/src/main/java/com/fixguild/core/entity/WorkOrderSeqEntity.java) | 工单号数据库日序列表：按 (tenant_id, seq_date) 递增生成 WOyyyyMMdd###### 编号（M3 临时方案，M5 迁移至 Redis） |

### ④ 平台配置与审计域（4 张表 · 已落地 0 张）

> 全局数据字典、租户级动态配置与全链路操作审计日志（P1/M5 规划表）

```mermaid
erDiagram
    sys_dict_type {
        bigint id PK "主键"
        varchar uid UK "业务ID"
        varchar dict_type UK "字典类型编码"
        varchar dict_name "字典名称"
        tinyint status "状态：1启用 0停用"
        tinyint is_system "是否系统内置"
    }
    sys_dict_data {
        bigint id PK "主键"
        varchar uid UK "业务ID"
        varchar dict_type FK "字典类型编码"
        varchar dict_label "字典标签"
        varchar dict_value "字典值"
        int sort "排序"
        tinyint status "状态：1启用 0停用"
        tinyint is_default "是否默认"
    }
    sys_config {
        bigint id PK "主键"
        varchar uid UK "业务ID"
        varchar tenant_id "租户编码，平台为0"
        varchar config_key "配置键"
        text config_value "配置值"
        tinyint config_type "1字符串 2数字 3布尔 4JSON"
    }
    sys_operate_log {
        bigint id PK "主键"
        varchar tenant_id "租户编码"
        bigint user_id FK "用户ID"
        varchar user_code "用户编码"
        varchar client_code "端"
        varchar module "模块"
        varchar operation "操作"
        tinyint status "1成功 0失败"
        varchar trace_id "链路ID"
        datetime create_time "创建时间"
    }
    sys_dict_type ||--o{ sys_dict_data : "字典类型包含字典项 [dict_type]"
```

| 表名 | 中文名 | 阶段 | 落地状态 | 多租户隔离 | 字段/索引 | Java Entity | 核心职责 |
|---|---|---|---|---|---:|---|---|
| [sys_dict_type](../sql/schema.sql#L168-L184) | 字典类型 | `M5` (P1) | ⬜ 规划中 | 全局共享表 | 12 / 2 | — | 全局数据字典类型定义表（如工单状态、优先级、来源、技师状态） |
| [sys_dict_data](../sql/schema.sql#L189-L209) | 字典数据 | `M5` (P1) | ⬜ 规划中 | 全局共享表 | 15 / 3 | — | 全局数据字典明细项表，通过 dict_type 逻辑归属于 sys_dict_type |
| [sys_config](../sql/schema.sql#L214-L230) | 租户配置 | `M5` (P1) | ⬜ 规划中 | 规划·租户隔离 | 12 / 2 | — | 平台及租户级 KV 动态配置表（支持字符串/数字/布尔/JSON 四种配置类型） |
| [sys_operate_log](../sql/schema.sql#L255-L278) | 操作日志 | `M5` (P1) | ⬜ 规划中 | 规划·租户隔离 | 18 / 3 | — | 接口操作审计日志：通过 AOP 异步落库，记录脱敏入参/出参、耗时与 trace_id |

### ⑤ 异步消息、导出与统计域（5 张表 · 已落地 0 张）

> RocketMQ 消费幂等与失败重试兜底、站内信通知、异步 Excel 导出任务与每日统计报表（M4/M5/M7 规划表）

```mermaid
erDiagram
    mq_consume_log {
        bigint id PK "主键"
        varchar tenant_id "租户编码"
        varchar topic "Topic"
        varchar consumer_group "消费组"
        varchar msg_id "消息ID"
        tinyint status "0处理中 1成功 2失败"
        int retry_count "重试次数"
        datetime consume_time "消费完成时间"
    }
    msg_fail {
        bigint id PK "主键"
        varchar tenant_id "租户编码"
        varchar topic "Topic"
        varchar tag "Tag"
        varchar msg_id "消息ID"
        tinyint status "0待重试 1重试中 2成功 3死信"
        int retry_count "重试次数"
        datetime next_retry_time "下次重试时间"
    }
    export_task {
        bigint id PK "主键"
        varchar uid UK "业务ID"
        varchar tenant_id "租户编码"
        varchar task_name "任务名称"
        varchar export_type "导出类型：WORK_ORDER/TECHNICIAN..."
        varchar file_key "对象存储 key"
        tinyint status "0待执行 1执行中 2成功 3失败"
        int total_count "总条数"
        int processed_count "已处理条数"
    }
    sys_notification {
        bigint id PK "主键"
        varchar uid UK "业务ID"
        varchar tenant_id "租户编码"
        bigint user_id FK "接收人ID"
        varchar title "标题"
        tinyint type "1系统 2工单 3提醒"
        varchar biz_type "业务类型"
        bigint biz_id "业务ID"
        tinyint read_status "0未读 1已读"
    }
    work_order_daily_stat {
        bigint id PK "主键"
        varchar tenant_id "租户编码"
        date stat_date "统计日期"
        int created_count "创建数"
        int completed_count "完工数"
        int canceled_count "取消数"
        int timeout_count "超时数"
        int avg_finish_minutes "平均完工分钟"
        decimal avg_score "平均评分"
    }
    msg_fail ||..o{ mq_consume_log : "MQ 失败重试与消费幂等协同 [msg_id]"
```

| 表名 | 中文名 | 阶段 | 落地状态 | 多租户隔离 | 字段/索引 | Java Entity | 核心职责 |
|---|---|---|---|---|---:|---|---|
| [mq_consume_log](../sql/schema.sql#L549-L564) | MQ 消费幂等 | `M4` (P2) | ⬜ 规划中 | 规划·可空租户归属 | 11 / 2 | — | RocketMQ 消费幂等记录表：通过唯一键 (topic, consumer_group, msg_id) 确保重复投递消息只消费一次 |
| [msg_fail](../sql/schema.sql#L569-L585) | MQ 失败消息 | `M4` (P2) | ⬜ 规划中 | 规划·可空租户归属 | 12 / 2 | — | MQ 消费/发送失败兜底表：记录失败消息体与下次重试时间，由定时任务补偿重投或转入死信人工介入 |
| [export_task](../sql/schema.sql#L590-L613) | 异步导出任务 | `M5` (P2) | ⬜ 规划中 | 规划·租户隔离 | 19 / 2 | — | 异步导出任务表：大批量导出（工单/技师等）先落任务单，后台流式写 Excel 上传 MinIO 并更新进度 |
| [sys_notification](../sql/schema.sql#L618-L635) | 站内信 | `M7` (P2) | ⬜ 规划中 | 规划·租户隔离 | 13 / 2 | — | 站内信通知表（二期扩展）：由工单状态变更/超时等 MQ 事件触发生成，支持按 biz_type + biz_id 跳转原单据 |
| [work_order_daily_stat](../sql/schema.sql#L640-L654) | 工单每日统计 | `M7` (P3) | ⬜ 规划中 | 规划·租户隔离 | 11 / 1 | — | 工单每日统计汇总表（三期扩展）：定时任务按 (tenant_id, stat_date) 预聚合创建/完工/取消/超时数及平均耗时评分 |

---

## 3. 全量逻辑关联关系对照表

> 以下列出全部应用层逻辑外键、跨模块引用与多态/派生协同关系（22 条通用 `tenant_id -> sys_tenant.tenant_code` 归属关系见 §4 多租户矩阵）。

### 3.1 核心业务关联（实线）（17 条）

| 源表.列（一端/被引用） | 目标表.列（多端/引用方） | 基数 | 关系语义 | 详细说明 |
|---|---|---|---|---|
| `sys_user.id` | `sys_user_role.user_id` | `1:0..N` | 用户拥有角色 | 一名用户在同租户下可分配多个角色，经 sys_user_role 关联 |
| `sys_role.id` | `sys_user_role.role_id` | `1:0..N` | 角色分配给用户 | 一个角色可分配给多名同租户用户，uk_tenant_user_role 保证唯一 |
| `sys_role.id` | `sys_role_menu.role_id` | `1:0..N` | 角色拥有菜单授权 | 租户角色通过 sys_role_menu 绑定可访问的菜单和权限码 |
| `sys_menu.id` | `sys_role_menu.menu_id` | `1:0..N` | 菜单授权给角色 | 全局菜单项可被各租户的多个角色引用授权 |
| `sys_menu.id` | `sys_menu.parent_id` | `0..1:0..N` | 父子菜单树（自引用） | parent_id=0 表示根节点，构成 M目录 → C菜单 → F按钮 层级树 |
| `sys_user.id` | `technician.user_id` | `1:0..1` | 绑定技师档案 | 技师端登录账号（client_code='technician'）与技师业务档案 1:0..1 绑定（uk_tenant_user） |
| `customer.id` | `equipment.customer_id` | `1:0..N` | 客户拥有设备 | 一个客户名下可登记多台维保设备，同租户内隔离 |
| `customer.id` | `work_order.customer_id` | `1:0..N` | 客户发起/关联工单 | 每张工单必须归属一名客户，并在 work_order.customer_name 冗余客户名 |
| `equipment.id` | `work_order.equipment_id` | `0..1:0..N` | 报修关联设备（可选） | 工单可选择具体故障设备（允许为空），并冗余 equipment_name |
| `technician.id` | `work_order.technician_id` | `0..1:0..N` | 当前指派技师 | 工单当前承接技师（待派单时为空），同步冗余 technician_name；技师端按此字段实现本人数据范围隔离 |
| `work_order.id` | `work_order_dispatch.order_id` | `1:0..N` | 工单派工历史 | 一张工单可产生多条派工记录（支持技师拒单后重新派单） |
| `technician.id` | `work_order_dispatch.technician_id` | `1:0..N` | 被派单技师 | 记录该次派工指派的目标技师，供技师端查询待接单与历史派工 |
| `work_order.id` | `work_order_log.order_id` | `1:0..N` | 工单状态时间线 | 工单全生命周期每次状态变迁必写一条日志，冗余 order_no 方便检索 |
| `work_order.id` | `work_order_attachment.order_id` | `1:0..N` | 工单附件 | 工单报修/施工/完工现场上传的照片、视频或 PDF 附件记录 |
| `work_order.id` | `work_order_command.order_id` | `0..1:0..N` | 工单请求幂等记录 | 建单/派单/接单/完工等写操作通过 (tenant_id, request_id) 防重，建单前 order_id 可暂为空 |
| `work_order.id` | `work_order_evaluation.order_id` | `1:0..1` | 工单满意度评价 | 二期扩展：每张完工工单最多一条评价（uk_tenant_order），评分同步冗余至 work_order.evaluation_score |
| `sys_dict_type.dict_type` | `sys_dict_data.dict_type` | `1:0..N` | 字典类型包含字典项 | 按字典类型编码（dict_type）逻辑关联，全局共享 |

### 3.2 跨模块用户与审计引用（虚线）（5 条）

| 源表.列（一端/被引用） | 目标表.列（多端/引用方） | 基数 | 关系语义 | 详细说明 |
|---|---|---|---|---|
| `sys_user.id` | `work_order.dispatcher_id` | `0..1:0..N` | 当前派单人账号 | 跨模块引用：指向执行派单操作的租户调度员 sys_user.id |
| `sys_user.id` | `work_order_dispatch.dispatcher_id` | `0..1:0..N` | 历史派单人账号 | 跨模块引用：记录每次派工操作的租户调度员 sys_user.id |
| `sys_user.id` | `sys_login_log.user_id` | `0..1:0..N` | 登录账号审计 | 账号存在时记录 user_id 与 user_code；账号不存在导致登录失败时可为空 |
| `sys_user.id` | `sys_operate_log.user_id` | `0..1:0..N` | 操作人审计 | 记录触发该次 API 请求的登录用户 user_id / user_code |
| `sys_user.id` | `sys_notification.user_id` | `1:0..N` | 站内信接收人 | 二期站内信定向投递给指定 sys_user.id |

### 3.3 多态字段、发号与派生协同（点划线）（7 条）

| 源表.列（一端/被引用） | 目标表.列（多端/引用方） | 基数 | 关系语义 | 详细说明 |
|---|---|---|---|---|
| `work_order_seq.seq_date` | `work_order.order_no` | `1:0..N` | 按日发号生成工单号 | 逻辑协同：按 (tenant_id, seq_date) 递增 current_value 拼接 WOyyyyMMdd###### 工单号（M5 迁 Redis） |
| `work_order.id` | `work_order_daily_stat.stat_date` | `0..N:1` | 按日聚合统计派生 | 三期派生：定时任务按 (tenant_id, stat_date) 统计每日工单创建/完工/取消/超时指标 |
| `work_order.id` | `sys_notification.biz_id` | `0..1:0..N` | 多态业务单据通知 | 多态引用：当 sys_notification.biz_type='WORK_ORDER' 时，biz_id 指向 work_order.id |
| `sys_user.id` | `work_order_log.operator_id` | `0..1:0..N` | 多态操作人（1~5） | 多态字段：配合 operator_type（1平台/2租户/3技师/4系统/5客户）指向对应主体 ID（系统自动操作时可为空） |
| `sys_user.id` | `work_order_attachment.uploader_id` | `0..1:0..N` | 多态上传人（1/2/3/5） | 多态字段：配合 uploader_type（1平台/2租户/3技师/5客户）记录附件上传者 |
| `sys_user.id` | `work_order_evaluation.evaluator_id` | `0..1:0..N` | 多态评价人（2/5） | 多态字段：配合 evaluator_type（2租户/5客户）记录工单评价提交人 |
| `msg_fail.msg_id` | `mq_consume_log.msg_id` | `0..N:0..1` | MQ 失败重试与消费幂等协同 | 逻辑协同：消费失败记录进入 msg_fail 定时重投，消费者仍通过 mq_consume_log (topic, consumer_group, msg_id) 保证幂等 |

---

## 4. 多租户隔离矩阵

| 隔离层级 | 表数量 | 机制说明 | 包含表 |
|---|---:|---|---|
| **全局共享表** | 4 | 无 `tenant_id` 字段，全平台共享（继承 `BaseEntity`） | `sys_tenant`、`sys_menu`、`sys_dict_type`、`sys_dict_data` |
| **MyBatis-Flex 自动隔离** | 13 | 继承 `TenantEntity` 或标注 `@Column(tenantId=true)`，由 `MyTenantFactory` 自动拼接 `tenant_id` | `sys_user`、`sys_role`、`sys_user_role`、`sys_role_menu`、`technician`、`customer`、`equipment`、`work_order`、`work_order_log`、`work_order_attachment`、`work_order_dispatch`、`work_order_command`、`work_order_seq` |
| **显式传参租户表（已落地）** | 1 | 表含 `tenant_id` 但未加自动拦截注解（如登录前写审计日志），业务代码显式控制 | `sys_login_log` |
| **规划·租户隔离表** | 6 | `tenant_id NOT NULL`，M4–M7 落地时按租户上下文隔离 | `sys_config`、`sys_operate_log`、`work_order_evaluation`、`export_task`、`sys_notification`、`work_order_daily_stat` |
| **规划·可空租户表** | 2 | `tenant_id DEFAULT NULL`，兼容平台级或无租户 MQ 消息 | `mq_consume_log`、`msg_fail` |

---

## 5. MySQL DDL / H2 DDL / Java Entity 一致性体检报告

> 自动交叉比对 [schema.sql](../sql/schema.sql)、[h2-schema.sql](../../web/src/main/resources/db/h2-schema.sql) 与已落地 Java Entity/Mapper（呼应开发计划 DoD「MySQL 与 H2 的 schema 字段、索引、默认值一致」）。

| 表名 | 阶段 | MySQL DDL | H2 DDL | Java Entity | Java Mapper | 体检状态 | 差异 / 提示 |
|---|---|---|---|---|---|---|---|
| `sys_tenant` | `M1` | ✅ | ✅ | ✅ | ✅ | ⚠️ 有差异 | ⚠️ h2-schema.sql 缺少索引：idx_status (status) |
| `sys_user` | `M2` | ✅ | ✅ | ✅ | ✅ | ⚠️ 有差异 | ⚠️ h2-schema.sql 缺少索引：idx_mobile_hash (mobile_hash) |
| `sys_role` | `M2` | ✅ | ✅ | ✅ | ✅ | ✅ 已对齐 | — |
| `sys_menu` | `M2` | ✅ | ✅ | ✅ | ✅ | ✅ 已对齐 | — |
| `sys_user_role` | `M2` | ✅ | ✅ | ✅ | ✅ | ✅ 已对齐 | — |
| `sys_role_menu` | `M2` | ✅ | ✅ | ✅ | ✅ | ✅ 已对齐 | — |
| `sys_dict_type` | `M5` | ✅ | ⬜ | ⬜ | ⬜ | ⬜ 规划待落地 | — |
| `sys_dict_data` | `M5` | ✅ | ⬜ | ⬜ | ⬜ | ⬜ 规划待落地 | — |
| `sys_config` | `M5` | ✅ | ⬜ | ⬜ | ⬜ | ⬜ 规划待落地 | — |
| `sys_login_log` | `M2` | ✅ | ✅ | ✅ | ✅ | ✅ 已对齐 | ℹ️ SysLoginLogEntity 含 tenant_id 但未启用 @Column(tenantId=true)，需业务层显式传参/过滤 |
| `sys_operate_log` | `M5` | ✅ | ⬜ | ⬜ | ⬜ | ⬜ 规划待落地 | — |
| `technician` | `M3` | ✅ | ✅ | ✅ | ✅ | ✅ 已对齐 | — |
| `customer` | `M3` | ✅ | ✅ | ✅ | ✅ | ✅ 已对齐 | — |
| `equipment` | `M3` | ✅ | ✅ | ✅ | ✅ | ✅ 已对齐 | — |
| `work_order` | `M3` | ✅ | ✅ | ✅ | ✅ | ✅ 已对齐 | ℹ️ WorkOrderEntity 含 version 字段（当前通过显式 SQL CAS 更新，未标注 @Column(version=true)） |
| `work_order_log` | `M3` | ✅ | ✅ | ✅ | ✅ | ✅ 已对齐 | — |
| `work_order_attachment` | `M3` | ✅ | ✅ | ✅ | ✅ | ✅ 已对齐 | — |
| `work_order_dispatch` | `M3` | ✅ | ✅ | ✅ | ✅ | ✅ 已对齐 | — |
| `work_order_evaluation` | `M7` | ✅ | ⬜ | ⬜ | ⬜ | ⬜ 规划待落地 | — |
| `work_order_command` | `M3` | ✅ | ✅ | ✅ | ✅ | ✅ 已对齐 | — |
| `work_order_seq` | `M3` | ✅ | ✅ | ✅ | ✅ | ✅ 已对齐 | — |
| `mq_consume_log` | `M4` | ✅ | ⬜ | ⬜ | ⬜ | ⬜ 规划待落地 | — |
| `msg_fail` | `M4` | ✅ | ⬜ | ⬜ | ⬜ | ⬜ 规划待落地 | — |
| `export_task` | `M5` | ✅ | ⬜ | ⬜ | ⬜ | ⬜ 规划待落地 | — |
| `sys_notification` | `M7` | ✅ | ⬜ | ⬜ | ⬜ | ⬜ 规划待落地 | — |
| `work_order_daily_stat` | `M7` | ✅ | ⬜ | ⬜ | ⬜ | ⬜ 规划待落地 | — |
