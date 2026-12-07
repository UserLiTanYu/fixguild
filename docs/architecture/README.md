# Fixguild · 匠盟 · 架构依赖与调用关系全景

> 自动生成时间：`2026-12-07 11:40` · 覆盖 **4 个模块 / 36 个包 / 126 个主代码类 / 346 条依赖与调用关系**。
>
> 💡 **交互式探索**：在浏览器直接打开离线图谱 **[dependency-graph.html](dependency-graph.html)**，支持模块/分层过滤、关键词与权限码检索、点击节点高亮上下游以及「聚焦调用树」视图。
>
> 🔄 **随迭代一键刷新**：M3–M6 新增或重构代码后，在仓库根目录执行：
> ```powershell
> node scripts/arch-graph/generate.mjs
> ```

## 0. 项目规模概览

| Maven 模块 | 主代码类数 | 模块依赖 | 核心职责与架构边界 |
|---|---:|---|---|
| **`web`** | 3 | `common`、`account`、`core` | 应用启动入口、跨模块组件装配与公共基础接口（不写核心业务逻辑）（允许依赖 common / account / core；禁止写核心业务逻辑） |
| **`account`** | 78 | `common` | 平台端/租户端/技师端三端登录、租户管理、RBAC 用户/角色/菜单与权限加载（仅允许依赖 common；禁止依赖 core / web） |
| **`core`** | 20 | `common` | 工单状态机、派工、客户、设备、技师、附件与序列号等核心业务领域（M3 演进中）（仅允许依赖 common；禁止依赖 account / web） |
| **`common`** | 25 | 无（基础层） | 统一响应/分页/实体基类、全局异常处理、TraceId、Sa-Token 鉴权拦截、多租户上下文与 MyBatis-Flex 配置（不依赖任何业务模块，只沉淀与业务无关的公共能力） |

---

## L1. 模块与包依赖全景

### 1.1 Maven 模块依赖边界

```mermaid
flowchart TB
    M_web["web (3 类)\nweb（启动与聚合）"]
    M_account["account (78 类)\naccount（账号与权限）"]
    M_core["core (20 类)\ncore（工单核心）"]
    M_common["common (25 类)\ncommon（公共基础设施）"]
    M_account --> M_common
    M_core --> M_common
    M_web --> M_common
    M_web --> M_account
    M_web --> M_core
    style M_web fill:#eff6ff,stroke:#2563eb,color:#1e3a8a
    style M_account fill:#f5f3ff,stroke:#7c3aed,color:#4c1d95
    style M_core fill:#ecfdf5,stroke:#059669,color:#065f46
    style M_common fill:#fffbeb,stroke:#d97706,color:#92400e
```

### 1.2 核心包级调用与依赖图

> 为避免高频数据载体（`param` / `vo` / `dto` / `common.domain` / `common.enums`）造成连线密集，下图仅展示**核心行为与数据访问包**之间的主要依赖方向；完整包清单见下表。

```mermaid
flowchart LR
    subgraph SG_web["web（启动与聚合）"]
        N_com_fixguild_web["web (1)"]
        N_com_fixguild_web_controller["web.controller (2)"]
    end
    subgraph SG_account["account（账号与权限）"]
        N_com_fixguild_account_controller_common["account.controller.common (1)"]
        N_com_fixguild_account_controller_platform["account.controller.platform (2)"]
        N_com_fixguild_account_controller_technician["account.controller.technician (1)"]
        N_com_fixguild_account_controller_tenant["account.controller.tenant (4)"]
        N_com_fixguild_account_entity["account.entity (7)"]
        N_com_fixguild_account_mapper["account.mapper (7)"]
        N_com_fixguild_account_security["account.security (2)"]
        N_com_fixguild_account_service_auth["account.service.auth (3)"]
        N_com_fixguild_account_service_auth_impl["account.service.auth.impl (3)"]
        N_com_fixguild_account_service_common["account.service.common (1)"]
        N_com_fixguild_account_service_common_impl["account.service.common.impl (1)"]
        N_com_fixguild_account_service_platform["account.service.platform (1)"]
        N_com_fixguild_account_service_platform_impl["account.service.platform.impl (1)"]
        N_com_fixguild_account_service_tenant["account.service.tenant (4)"]
        N_com_fixguild_account_service_tenant_impl["account.service.tenant.impl (4)"]
        N_com_fixguild_account_support["account.support (3)"]
    end
    subgraph SG_core["core（工单核心）"]
        N_com_fixguild_core_entity["core.entity (9)"]
        N_com_fixguild_core_enums["core.enums (2)"]
        N_com_fixguild_core_mapper["core.mapper (9)"]
    end
    subgraph SG_common["common（公共基础设施）"]
        N_com_fixguild_common_annotation["common.annotation (1)"]
        N_com_fixguild_common_aspect["common.aspect (1)"]
        N_com_fixguild_common_auth["common.auth (4)"]
        N_com_fixguild_common_config["common.config (3)"]
        N_com_fixguild_common_exception["common.exception (2)"]
        N_com_fixguild_common_filter["common.filter (1)"]
        N_com_fixguild_common_interceptor["common.interceptor (1)"]
        N_com_fixguild_common_listener["common.listener (1)"]
        N_com_fixguild_common_tenant["common.tenant (2)"]
    end
    N_com_fixguild_account_controller_common --> N_com_fixguild_account_service_auth
    N_com_fixguild_account_controller_common --> N_com_fixguild_account_service_common
    N_com_fixguild_account_controller_common --> N_com_fixguild_common_auth
    N_com_fixguild_account_controller_platform --> N_com_fixguild_account_service_auth
    N_com_fixguild_account_controller_platform --> N_com_fixguild_account_service_platform
    N_com_fixguild_common_config -.-> N_com_fixguild_account_controller_platform
    N_com_fixguild_account_controller_technician --> N_com_fixguild_account_service_auth
    N_com_fixguild_account_controller_tenant --> N_com_fixguild_account_service_auth
    N_com_fixguild_account_controller_tenant --> N_com_fixguild_account_service_tenant
    N_com_fixguild_common_config -.-> N_com_fixguild_account_controller_tenant
    N_com_fixguild_account_mapper --> N_com_fixguild_account_entity
    N_com_fixguild_account_security --> N_com_fixguild_account_service_auth
    N_com_fixguild_account_security --> N_com_fixguild_common_auth
    N_com_fixguild_account_service_auth_impl --> N_com_fixguild_account_service_auth
    N_com_fixguild_account_service_auth_impl --> N_com_fixguild_account_mapper
    N_com_fixguild_account_service_auth_impl --> N_com_fixguild_account_support
    N_com_fixguild_account_service_auth_impl --> N_com_fixguild_account_security
    N_com_fixguild_account_service_common_impl --> N_com_fixguild_account_service_common
    N_com_fixguild_account_service_common_impl --> N_com_fixguild_account_mapper
    N_com_fixguild_account_service_common_impl --> N_com_fixguild_account_security
    N_com_fixguild_account_service_common_impl --> N_com_fixguild_account_support
    N_com_fixguild_account_service_platform_impl --> N_com_fixguild_account_service_platform
    N_com_fixguild_account_service_platform_impl --> N_com_fixguild_account_mapper
    N_com_fixguild_account_service_platform_impl --> N_com_fixguild_account_service_tenant
    N_com_fixguild_account_service_platform_impl --> N_com_fixguild_account_support
    N_com_fixguild_common_aspect -.-> N_com_fixguild_account_service_platform_impl
    N_com_fixguild_account_service_tenant_impl --> N_com_fixguild_account_service_tenant
    N_com_fixguild_account_service_tenant_impl --> N_com_fixguild_account_mapper
    N_com_fixguild_account_service_tenant_impl --> N_com_fixguild_account_support
    N_com_fixguild_account_service_tenant_impl --> N_com_fixguild_common_auth
    N_com_fixguild_common_aspect -.-> N_com_fixguild_account_service_tenant_impl
    N_com_fixguild_account_service_tenant_impl --> N_com_fixguild_common_tenant
    N_com_fixguild_account_service_tenant_impl --> N_com_fixguild_account_security
    N_com_fixguild_core_mapper --> N_com_fixguild_core_entity
    N_com_fixguild_common_aspect --> N_com_fixguild_common_tenant
    N_com_fixguild_common_config --> N_com_fixguild_common_listener
    N_com_fixguild_common_config --> N_com_fixguild_common_interceptor
    N_com_fixguild_common_interceptor -.-> N_com_fixguild_common_auth
    N_com_fixguild_common_interceptor --> N_com_fixguild_common_tenant
    N_com_fixguild_common_listener --> N_com_fixguild_common_auth
    N_com_fixguild_common_auth -.-> N_com_fixguild_web_controller
    N_com_fixguild_common_interceptor -.-> N_com_fixguild_account_controller_common
    N_com_fixguild_common_auth -.-> N_com_fixguild_account_controller_platform
    N_com_fixguild_common_auth -.-> N_com_fixguild_account_controller_technician
    N_com_fixguild_common_auth -.-> N_com_fixguild_account_controller_tenant
    N_com_fixguild_web -.-> N_com_fixguild_common_filter
    N_com_fixguild_web -.-> N_com_fixguild_common_config
    N_com_fixguild_common_filter -.-> N_com_fixguild_common_interceptor
    N_com_fixguild_common_config -.-> N_com_fixguild_account_security
    N_com_fixguild_common_config -.-> N_com_fixguild_common_tenant
    N_com_fixguild_common_aspect -.-> N_com_fixguild_common_annotation
```

### 1.3 全量包职责清册

| 模块 | 包名 | 文件数 | 职责说明 |
|---|---|---:|---|
| `web` | `com.fixguild.web` | 1 | Web 启动模块根包：Spring Boot 启动入口与组件/Mapper 扫描装配 |
| `web` | `com.fixguild.web.controller` | 2 | 公共 Web 接口：健康检查探针与 Swagger 旧版路径兼容跳转 |
| `account` | `com.fixguild.account.controller.common` | 1 | 登录态公共接口：当前用户信息、权限菜单树、退出登录与修改密码 |
| `account` | `com.fixguild.account.controller.platform` | 2 | 平台端控制器：平台管理员登录与租户分页/新增/编辑/详情/启停 |
| `account` | `com.fixguild.account.controller.technician` | 1 | 技师端控制器：技师登录入口 |
| `account` | `com.fixguild.account.controller.tenant` | 4 | 租户端控制器：租户登录及本租户内用户、角色、菜单管理接口 |
| `account` | `com.fixguild.account.dto` | 1 | 账号域内部传输对象：客户端 IP 与 User-Agent 等请求元信息 |
| `account` | `com.fixguild.account.entity` | 7 | 账号域数据库实体：映射 sys_tenant / sys_user / sys_role / sys_menu / sys_login_log 等表 |
| `account` | `com.fixguild.account.enums` | 3 | 账号域枚举：数据权限范围（DataScope）、登录方式（LoginType）、菜单类型（MenuType） |
| `account` | `com.fixguild.account.mapper` | 7 | 账号域数据访问层（MyBatis-Flex BaseMapper）：租户/用户/角色/菜单/关联与登录日志表 |
| `account` | `com.fixguild.account.param` | 19 | 账号域接口入参：带 Jakarta Validation 校验规则的查询、创建、编辑、状态变更参数 |
| `account` | `com.fixguild.account.security` | 2 | 安全扩展组件：Sa-Token StpInterface 权限回调实现与登录失败防爆破锁定器 |
| `account` | `com.fixguild.account.service.auth` | 3 | 认证鉴权服务接口：三端登录、登录日志记录与 RBAC 权限快照查询 |
| `account` | `com.fixguild.account.service.auth.impl` | 3 | 认证鉴权服务实现：密码校验、锁定防护、Sa-Token 会话写入与 RBAC 链路查询 |
| `account` | `com.fixguild.account.service.common` | 1 | 当前登录用户账号服务接口：自助改密等通用账号能力 |
| `account` | `com.fixguild.account.service.common.impl` | 1 | 当前登录用户账号服务实现：旧密码校验、BCrypt 更新与失败计数清理 |
| `account` | `com.fixguild.account.service.platform` | 1 | 平台端管理服务接口：平台租户生命周期管理 |
| `account` | `com.fixguild.account.service.platform.impl` | 1 | 平台端管理服务实现：租户 CRUD、开户跨租户初始化管理员与手机号脱敏 |
| `account` | `com.fixguild.account.service.tenant` | 4 | 租户端业务服务接口：新租户自动初始化、用户管理、角色与菜单绑定 |
| `account` | `com.fixguild.account.service.tenant.impl` | 4 | 租户端业务服务实现：租户内用户/角色/菜单 CRUD、上限校验与防误删最后管理员 |
| `account` | `com.fixguild.account.support` | 3 | 账号域辅助工具：BCrypt/初始密码/用户编码生成、菜单树构建与内置角色常量 |
| `account` | `com.fixguild.account.vo` | 10 | 账号域接口出参：脱敏与字段裁剪后的视图对象，避免 Entity 直接暴露 |
| `core` | `com.fixguild.core.entity` | 9 | 工单核心域实体：客户、设备、技师、工单主表、派工单、操作日志、附件、序号与幂等指令表 |
| `core` | `com.fixguild.core.enums` | 2 | 工单核心枚举与状态机：WorkOrderStatus 与 WorkOrderAction 统一约束合法状态流转 |
| `core` | `com.fixguild.core.mapper` | 9 | 工单核心域数据访问层（MyBatis-Flex BaseMapper）：对应 9 张工单核心业务表 |
| `common` | `com.fixguild.common.annotation` | 1 | 通用注解：如 @IgnoreTenant（临时关闭多租户自动 SQL 过滤） |
| `common` | `com.fixguild.common.aspect` | 1 | 通用 AOP 切面：拦截 @IgnoreTenant 并在执行前后安全切换与恢复租户忽略标记 |
| `common` | `com.fixguild.common.auth` | 4 | 鉴权上下文与常量：LoginContext 线程变量、LoginUser 快照、白名单与会话常量 |
| `common` | `com.fixguild.common.config` | 3 | 框架全局配置：Sa-Token 拦截链注册、MyBatis-Flex 方言/SQL 审计/监听器、OpenAPI 鉴权头 |
| `common` | `com.fixguild.common.domain` | 5 | 公共模型基类：统一响应 CommonResponse、分页 PageParam/PageResult、实体基类 BaseEntity/TenantEntity |
| `common` | `com.fixguild.common.enums` | 4 | 公共枚举：客户端标识 ClientCode、启停状态 EnableStatus、是否标记 YesNo、统一错误码 ErrorCode |
| `common` | `com.fixguild.common.exception` | 2 | 统一异常体系：BusinessException 业务异常与 GlobalExceptionHandler 全局异常转换器 |
| `common` | `com.fixguild.common.filter` | 1 | Servlet 过滤器：TraceIdFilter 为全链路注入 MDC traceId 与 X-Trace-Id 响应头 |
| `common` | `com.fixguild.common.interceptor` | 1 | Spring MVC 拦截器：SaTokenAuthInterceptor 校验登录态、端匹配、写入租户/用户上下文并续期 |
| `common` | `com.fixguild.common.listener` | 1 | MyBatis-Flex 实体监听器：AuditFieldListener 自动填充创建/更新人及时间戳与逻辑删除默认值 |
| `common` | `com.fixguild.common.tenant` | 2 | 多租户基础设施：TenantContext 线程上下文与 MyTenantFactory 自动拼接 tenant_id 条件 |

---

## L2. HTTP 请求全链路与 Spring 横切机制

Spring Boot 项目的很多关键协作并非通过直接 `import` 完成，而是由 Filter、Interceptor、AOP 切面、MyBatis-Flex 监听器与全局异常处理在运行时串联：

```mermaid
flowchart LR
    REQ(("HTTP 请求")) --> TF["TraceIdFilter\n注入 MDC traceId 与响应头"]
    TF --> SAI["SaTokenAuthInterceptor\n校验登录态与 client-code"]
    SAI -.检查白名单.-> AW["AuthWhitelist\n登录/健康检查/文档放行"]
    SAI -.写入线程上下文.-> CTX["TenantContext / LoginContext\n线程级租户与用户上下文"]
    SAI --> SIC["SaTokenConfig (SaInterceptor)\n解析 @SaCheckPermission"]
    SIC -.权限回调.-> STP["StpInterfaceImpl\nSa-Token 权限提供者"]
    STP --> AUTH["AuthServiceImpl\n查 RBAC 角色与权限码"]
    SIC --> CTRL["Controller 层\n入参 @Valid 与路由分发"]
    CTRL --> SVC["Service 实现层\n业务规则与 @Transactional"]
    ITA["IgnoreTenantAspect\n拦截 @IgnoreTenant"] -.临时关闭租户过滤.-> CTX
    ITA -.环绕织入.-> SVC
    SVC --> MAP["Mapper 层 (MyBatis-Flex)"]
    MTF["MyTenantFactory\n自动拼接 tenant_id"] -.读取租户.-> CTX
    MTF -.拦截 SQL.-> MAP
    AFL["AuditFieldListener\n自动填充审计字段"] -.读取操作人.-> CTX
    AFL -.Insert/Update 监听.-> MAP
    MAP --> DB[("MySQL / H2 数据库")]
    CTRL -.异常抛出.-> GEH["GlobalExceptionHandler\n统一转换 CommonResponse"]
    SVC -.BusinessException.-> GEH
    SIC -.NotLogin / NotPermission.-> GEH
```

### 2.1 请求运行时全链路 8 阶段涉及文件

| 执行阶段 | 说明 | 涉及文件 |
|---|---|---|
| **① 启动与配置** | 应用入口与框架装配 | `MyBatisFlexConfig`、`OpenApiConfig`、`SaTokenConfig`、`WebApplication` |
| **② 过滤拦截与上下文** | TraceId、登录态与线程变量 | `AuthConstants`、`AuthWhitelist`、`LoginContext`、`LoginUser`、`SaTokenAuthInterceptor`、`TenantContext`、`TraceIdFilter` |
| **③ 权限回调与安全** | RBAC 回调与防爆破锁定 | `LoginAttemptGuard`、`StpInterfaceImpl` |
| **④ HTTP 控制器入口** | 全部对外 API 路由入口 | `CurrentUserController`、`PlatformLoginController`、`PlatformTenantController`、`TechnicianLoginController`、`TenantLoginController`、`TenantMenuController`、`TenantRoleController`、`TenantUserController`、`DocRedirectController`、`HealthController` |
| **⑤ 业务服务接口** | 领域服务契约定义 | `AuthService`、`CurrentUserService`、`LoginRecordService`、`LoginService`、`PlatformTenantService`、`TenantMenuService`、`TenantProvisionService`、`TenantRoleService`、`TenantUserService` |
| **⑥ 业务实现与 AOP** | 事务、@IgnoreTenant 与工具 | `AccountCredentialGenerator`、`AuthServiceImpl`、`CurrentUserServiceImpl`、`LoginRecordServiceImpl`、`LoginServiceImpl`、`MenuTreeBuilder`、`PlatformTenantServiceImpl`、`TenantMenuServiceImpl`、`TenantProvisionServiceImpl`、`TenantRoleServiceImpl`、`TenantUserServiceImpl`、`IgnoreTenant`、`IgnoreTenantAspect` |
| **⑦ 数据访问与 ORM** | Mapper、多租户与审计填充 | `SysLoginLogMapper`、`SysMenuMapper`、`SysRoleMapper`、`SysRoleMenuMapper`、`SysTenantMapper`、`SysUserMapper`、`SysUserRoleMapper`、`AuditFieldListener`、`MyTenantFactory` |
| **⑧ 全局异常与响应** | 统一异常处理与返回体封装 | `BusinessException`、`CommonResponse`、`ErrorCode`、`GlobalExceptionHandler` |

---

## L3. 核心业务域调用关系图

> 箭头图例：`-->` 表示 Spring 注入调用 / 静态调用 / 实体映射；`-.实现.->` 表示实现类绑定接口；`-.AOP.->` 表示切面隐式拦截。

### 3.1 三端登录与登录审计链路

平台端、租户端、技师端统一委托 LoginService 完成租户校验、防爆破锁定检查、BCrypt 校验、Sa-Token 会话写入与独立事务登录日志落库。

```mermaid
flowchart LR
    N_com_fixguild_account_controller_platform_PlatformLoginController["PlatformLoginController\n平台端登录接口"]
    N_com_fixguild_account_controller_technician_TechnicianLoginController["TechnicianLoginController\n技师端登录接口"]
    N_com_fixguild_account_controller_tenant_TenantLoginController["TenantLoginController\n租户端登录接口"]
    N_com_fixguild_account_mapper_SysLoginLogMapper[("SysLoginLogMapper\n登录日志 Mapper")]
    N_com_fixguild_account_mapper_SysTenantMapper[("SysTenantMapper\n租户表 Mapper")]
    N_com_fixguild_account_mapper_SysUserMapper[("SysUserMapper\n用户 Mapper")]
    N_com_fixguild_account_security_LoginAttemptGuard["LoginAttemptGuard\n登录失败锁定"]
    N_com_fixguild_account_service_auth_LoginRecordService["LoginRecordService\n登录结果记录服务"]
    N_com_fixguild_account_service_auth_LoginService["LoginService\n登录服务"]
    N_com_fixguild_account_service_auth_impl_LoginRecordServiceImpl["LoginRecordServiceImpl\n登录结果记录服务实现"]
    N_com_fixguild_account_service_auth_impl_LoginServiceImpl["LoginServiceImpl\n登录服务实现"]
    N_com_fixguild_account_support_AccountCredentialGenerator["AccountCredentialGenerator\n账号凭据生成工具"]
    N_com_fixguild_account_controller_platform_PlatformLoginController --> N_com_fixguild_account_service_auth_LoginService
    N_com_fixguild_account_controller_technician_TechnicianLoginController --> N_com_fixguild_account_service_auth_LoginService
    N_com_fixguild_account_controller_tenant_TenantLoginController --> N_com_fixguild_account_service_auth_LoginService
    N_com_fixguild_account_service_auth_impl_LoginRecordServiceImpl -.实现.-> N_com_fixguild_account_service_auth_LoginRecordService
    N_com_fixguild_account_service_auth_impl_LoginRecordServiceImpl --> N_com_fixguild_account_mapper_SysUserMapper
    N_com_fixguild_account_service_auth_impl_LoginRecordServiceImpl --> N_com_fixguild_account_mapper_SysLoginLogMapper
    N_com_fixguild_account_service_auth_impl_LoginServiceImpl -.实现.-> N_com_fixguild_account_service_auth_LoginService
    N_com_fixguild_account_service_auth_impl_LoginServiceImpl --> N_com_fixguild_account_mapper_SysUserMapper
    N_com_fixguild_account_service_auth_impl_LoginServiceImpl --> N_com_fixguild_account_mapper_SysTenantMapper
    N_com_fixguild_account_service_auth_impl_LoginServiceImpl --> N_com_fixguild_account_security_LoginAttemptGuard
    N_com_fixguild_account_service_auth_impl_LoginServiceImpl --> N_com_fixguild_account_service_auth_LoginRecordService
    N_com_fixguild_account_service_auth_impl_LoginServiceImpl -->|静态调用| N_com_fixguild_account_support_AccountCredentialGenerator
    style N_com_fixguild_account_controller_platform_PlatformLoginController fill:#dbeafe,stroke:#2563eb,color:#1e3a8a
    style N_com_fixguild_account_controller_technician_TechnicianLoginController fill:#dbeafe,stroke:#2563eb,color:#1e3a8a
    style N_com_fixguild_account_controller_tenant_TenantLoginController fill:#dbeafe,stroke:#2563eb,color:#1e3a8a
    style N_com_fixguild_account_mapper_SysLoginLogMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_account_mapper_SysTenantMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_account_mapper_SysUserMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_account_security_LoginAttemptGuard fill:#ffedd5,stroke:#ea580c,color:#9a3412
    style N_com_fixguild_account_service_auth_LoginRecordService fill:#ede9fe,stroke:#7c3aed,color:#4c1d95
    style N_com_fixguild_account_service_auth_LoginService fill:#ede9fe,stroke:#7c3aed,color:#4c1d95
    style N_com_fixguild_account_service_auth_impl_LoginRecordServiceImpl fill:#f3e8ff,stroke:#6d28d9,color:#3b0764
    style N_com_fixguild_account_service_auth_impl_LoginServiceImpl fill:#f3e8ff,stroke:#6d28d9,color:#3b0764
```

### 3.2 当前用户与 RBAC 鉴权加载链路

既服务前端查询当前用户信息/权限菜单树/修改密码，也承接 Sa-Token 鉴权拦截器对 StpInterfaceImpl 的实时角色与权限码回调。

```mermaid
flowchart LR
    N_com_fixguild_account_controller_common_CurrentUserController["CurrentUserController\n当前登录用户接口"]
    N_com_fixguild_account_mapper_SysMenuMapper[("SysMenuMapper\n菜单/权限 Mapper")]
    N_com_fixguild_account_mapper_SysRoleMapper[("SysRoleMapper\n角色 Mapper")]
    N_com_fixguild_account_mapper_SysRoleMenuMapper[("SysRoleMenuMapper\n角色菜单 Mapper")]
    N_com_fixguild_account_mapper_SysUserMapper[("SysUserMapper\n用户 Mapper")]
    N_com_fixguild_account_mapper_SysUserRoleMapper[("SysUserRoleMapper\n用户角色 Mapper")]
    N_com_fixguild_account_security_LoginAttemptGuard["LoginAttemptGuard\n登录失败锁定"]
    N_com_fixguild_account_security_StpInterfaceImpl["StpInterfaceImpl\nSa-Token 权限数据提供者"]
    N_com_fixguild_account_service_auth_AuthService["AuthService\n登录用户权限查询服务"]
    N_com_fixguild_account_service_common_CurrentUserService["CurrentUserService\n用户账号服务"]
    N_com_fixguild_account_service_auth_impl_AuthServiceImpl["AuthServiceImpl\n登录用户权限查询服务实现"]
    N_com_fixguild_account_service_common_impl_CurrentUserServiceImpl["CurrentUserServiceImpl\n用户账号服务实现"]
    N_com_fixguild_account_support_AccountCredentialGenerator["AccountCredentialGenerator\n账号凭据生成工具"]
    N_com_fixguild_account_support_MenuTreeBuilder["MenuTreeBuilder\n菜单树构建器"]
    N_com_fixguild_account_controller_common_CurrentUserController --> N_com_fixguild_account_service_auth_AuthService
    N_com_fixguild_account_controller_common_CurrentUserController --> N_com_fixguild_account_service_common_CurrentUserService
    N_com_fixguild_account_security_StpInterfaceImpl --> N_com_fixguild_account_service_auth_AuthService
    N_com_fixguild_account_service_auth_impl_AuthServiceImpl -.实现.-> N_com_fixguild_account_service_auth_AuthService
    N_com_fixguild_account_service_auth_impl_AuthServiceImpl --> N_com_fixguild_account_mapper_SysUserMapper
    N_com_fixguild_account_service_auth_impl_AuthServiceImpl --> N_com_fixguild_account_mapper_SysUserRoleMapper
    N_com_fixguild_account_service_auth_impl_AuthServiceImpl --> N_com_fixguild_account_mapper_SysRoleMapper
    N_com_fixguild_account_service_auth_impl_AuthServiceImpl --> N_com_fixguild_account_mapper_SysRoleMenuMapper
    N_com_fixguild_account_service_auth_impl_AuthServiceImpl --> N_com_fixguild_account_mapper_SysMenuMapper
    N_com_fixguild_account_service_auth_impl_AuthServiceImpl -->|静态调用| N_com_fixguild_account_support_MenuTreeBuilder
    N_com_fixguild_account_service_common_impl_CurrentUserServiceImpl -.实现.-> N_com_fixguild_account_service_common_CurrentUserService
    N_com_fixguild_account_service_common_impl_CurrentUserServiceImpl --> N_com_fixguild_account_mapper_SysUserMapper
    N_com_fixguild_account_service_common_impl_CurrentUserServiceImpl --> N_com_fixguild_account_security_LoginAttemptGuard
    N_com_fixguild_account_service_common_impl_CurrentUserServiceImpl -->|静态调用| N_com_fixguild_account_support_AccountCredentialGenerator
    style N_com_fixguild_account_controller_common_CurrentUserController fill:#dbeafe,stroke:#2563eb,color:#1e3a8a
    style N_com_fixguild_account_mapper_SysMenuMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_account_mapper_SysRoleMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_account_mapper_SysRoleMenuMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_account_mapper_SysUserMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_account_mapper_SysUserRoleMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_account_security_LoginAttemptGuard fill:#ffedd5,stroke:#ea580c,color:#9a3412
    style N_com_fixguild_account_security_StpInterfaceImpl fill:#ffedd5,stroke:#ea580c,color:#9a3412
    style N_com_fixguild_account_service_auth_AuthService fill:#ede9fe,stroke:#7c3aed,color:#4c1d95
    style N_com_fixguild_account_service_common_CurrentUserService fill:#ede9fe,stroke:#7c3aed,color:#4c1d95
    style N_com_fixguild_account_service_auth_impl_AuthServiceImpl fill:#f3e8ff,stroke:#6d28d9,color:#3b0764
    style N_com_fixguild_account_service_common_impl_CurrentUserServiceImpl fill:#f3e8ff,stroke:#6d28d9,color:#3b0764
```

### 3.3 平台端租户管理与新租户自动初始化链路

平台管理员管理租户生命周期；新增租户时通过 @IgnoreTenant 跨租户创建初始管理员，并同事务调用 TenantProvisionService 初始化默认管理员角色与租户端菜单权限。

```mermaid
flowchart LR
    N_com_fixguild_account_controller_platform_PlatformTenantController["PlatformTenantController\n平台端租户管理接口"]
    N_com_fixguild_common_aspect_IgnoreTenantAspect["IgnoreTenantAspect\n@IgnoreTenant 切…"]
    N_com_fixguild_account_mapper_SysMenuMapper[("SysMenuMapper\n菜单/权限 Mapper")]
    N_com_fixguild_account_mapper_SysRoleMapper[("SysRoleMapper\n角色 Mapper")]
    N_com_fixguild_account_mapper_SysRoleMenuMapper[("SysRoleMenuMapper\n角色菜单 Mapper")]
    N_com_fixguild_account_mapper_SysTenantMapper[("SysTenantMapper\n租户表 Mapper")]
    N_com_fixguild_account_mapper_SysUserMapper[("SysUserMapper\n用户 Mapper")]
    N_com_fixguild_account_mapper_SysUserRoleMapper[("SysUserRoleMapper\n用户角色 Mapper")]
    N_com_fixguild_account_service_platform_PlatformTenantService["PlatformTenantService\n租户管理服务"]
    N_com_fixguild_account_service_tenant_TenantProvisionService["TenantProvisionService\n租户开通初始化服务"]
    N_com_fixguild_account_service_platform_impl_PlatformTenantServiceImpl["PlatformTenantServiceImpl\n租户管理服务实现"]
    N_com_fixguild_account_service_tenant_impl_TenantProvisionServiceImpl["TenantProvisionServiceImpl\n租户开通初始化服务实现"]
    N_com_fixguild_account_support_AccountCredentialGenerator["AccountCredentialGenerator\n账号凭据生成工具"]
    N_com_fixguild_account_controller_platform_PlatformTenantController --> N_com_fixguild_account_service_platform_PlatformTenantService
    N_com_fixguild_account_service_platform_impl_PlatformTenantServiceImpl -.实现.-> N_com_fixguild_account_service_platform_PlatformTenantService
    N_com_fixguild_account_service_platform_impl_PlatformTenantServiceImpl --> N_com_fixguild_account_mapper_SysTenantMapper
    N_com_fixguild_account_service_platform_impl_PlatformTenantServiceImpl --> N_com_fixguild_account_mapper_SysUserMapper
    N_com_fixguild_account_service_platform_impl_PlatformTenantServiceImpl --> N_com_fixguild_account_service_tenant_TenantProvisionService
    N_com_fixguild_account_service_platform_impl_PlatformTenantServiceImpl -->|静态调用| N_com_fixguild_account_support_AccountCredentialGenerator
    N_com_fixguild_common_aspect_IgnoreTenantAspect -.AOP.-> N_com_fixguild_account_service_platform_impl_PlatformTenantServiceImpl
    N_com_fixguild_account_service_tenant_impl_TenantProvisionServiceImpl -.实现.-> N_com_fixguild_account_service_tenant_TenantProvisionService
    N_com_fixguild_account_service_tenant_impl_TenantProvisionServiceImpl --> N_com_fixguild_account_mapper_SysRoleMapper
    N_com_fixguild_account_service_tenant_impl_TenantProvisionServiceImpl --> N_com_fixguild_account_mapper_SysMenuMapper
    N_com_fixguild_account_service_tenant_impl_TenantProvisionServiceImpl --> N_com_fixguild_account_mapper_SysUserRoleMapper
    N_com_fixguild_account_service_tenant_impl_TenantProvisionServiceImpl --> N_com_fixguild_account_mapper_SysRoleMenuMapper
    N_com_fixguild_common_aspect_IgnoreTenantAspect -.AOP.-> N_com_fixguild_account_service_tenant_impl_TenantProvisionServiceImpl
    style N_com_fixguild_account_controller_platform_PlatformTenantController fill:#dbeafe,stroke:#2563eb,color:#1e3a8a
    style N_com_fixguild_common_aspect_IgnoreTenantAspect fill:#ffedd5,stroke:#ea580c,color:#9a3412
    style N_com_fixguild_account_mapper_SysMenuMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_account_mapper_SysRoleMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_account_mapper_SysRoleMenuMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_account_mapper_SysTenantMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_account_mapper_SysUserMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_account_mapper_SysUserRoleMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_account_service_platform_PlatformTenantService fill:#ede9fe,stroke:#7c3aed,color:#4c1d95
    style N_com_fixguild_account_service_tenant_TenantProvisionService fill:#ede9fe,stroke:#7c3aed,color:#4c1d95
    style N_com_fixguild_account_service_platform_impl_PlatformTenantServiceImpl fill:#f3e8ff,stroke:#6d28d9,color:#3b0764
    style N_com_fixguild_account_service_tenant_impl_TenantProvisionServiceImpl fill:#f3e8ff,stroke:#6d28d9,color:#3b0764
```

### 3.4 租户端用户、角色与菜单管理链路

租户管理员在本租户隔离范围内维护用户、角色与菜单授权；包含用户上限校验、禁止删除最后一个管理员、停用/删号即时踢下线等安全保护。

```mermaid
flowchart LR
    N_com_fixguild_account_controller_tenant_TenantMenuController["TenantMenuController\n租户端菜单管理接口"]
    N_com_fixguild_account_controller_tenant_TenantRoleController["TenantRoleController\n租户端角色管理接口"]
    N_com_fixguild_account_controller_tenant_TenantUserController["TenantUserController\n租户端用户管理接口"]
    N_com_fixguild_account_mapper_SysMenuMapper[("SysMenuMapper\n菜单/权限 Mapper")]
    N_com_fixguild_account_mapper_SysRoleMapper[("SysRoleMapper\n角色 Mapper")]
    N_com_fixguild_account_mapper_SysRoleMenuMapper[("SysRoleMenuMapper\n角色菜单 Mapper")]
    N_com_fixguild_account_mapper_SysTenantMapper[("SysTenantMapper\n租户表 Mapper")]
    N_com_fixguild_account_mapper_SysUserMapper[("SysUserMapper\n用户 Mapper")]
    N_com_fixguild_account_mapper_SysUserRoleMapper[("SysUserRoleMapper\n用户角色 Mapper")]
    N_com_fixguild_account_security_LoginAttemptGuard["LoginAttemptGuard\n登录失败锁定"]
    N_com_fixguild_account_service_tenant_TenantMenuService["TenantMenuService\n菜单查询服务"]
    N_com_fixguild_account_service_tenant_TenantRoleService["TenantRoleService\n租户端角色管理服务"]
    N_com_fixguild_account_service_tenant_TenantUserService["TenantUserService\n租户端用户管理服务"]
    N_com_fixguild_account_service_tenant_impl_TenantMenuServiceImpl["TenantMenuServiceImpl\n菜单查询服务实现"]
    N_com_fixguild_account_service_tenant_impl_TenantRoleServiceImpl["TenantRoleServiceImpl\n租户端角色管理服务实现"]
    N_com_fixguild_account_service_tenant_impl_TenantUserServiceImpl["TenantUserServiceImpl\n租户端用户管理服务实现"]
    N_com_fixguild_account_support_AccountCredentialGenerator["AccountCredentialGenerator\n账号凭据生成工具"]
    N_com_fixguild_account_support_MenuTreeBuilder["MenuTreeBuilder\n菜单树构建器"]
    N_com_fixguild_account_controller_tenant_TenantMenuController --> N_com_fixguild_account_service_tenant_TenantMenuService
    N_com_fixguild_account_controller_tenant_TenantRoleController --> N_com_fixguild_account_service_tenant_TenantRoleService
    N_com_fixguild_account_controller_tenant_TenantUserController --> N_com_fixguild_account_service_tenant_TenantUserService
    N_com_fixguild_account_service_tenant_impl_TenantMenuServiceImpl -.实现.-> N_com_fixguild_account_service_tenant_TenantMenuService
    N_com_fixguild_account_service_tenant_impl_TenantMenuServiceImpl --> N_com_fixguild_account_mapper_SysMenuMapper
    N_com_fixguild_account_service_tenant_impl_TenantMenuServiceImpl -->|静态调用| N_com_fixguild_account_support_MenuTreeBuilder
    N_com_fixguild_account_service_tenant_impl_TenantRoleServiceImpl -.实现.-> N_com_fixguild_account_service_tenant_TenantRoleService
    N_com_fixguild_account_service_tenant_impl_TenantRoleServiceImpl --> N_com_fixguild_account_mapper_SysRoleMapper
    N_com_fixguild_account_service_tenant_impl_TenantRoleServiceImpl --> N_com_fixguild_account_mapper_SysMenuMapper
    N_com_fixguild_account_service_tenant_impl_TenantRoleServiceImpl --> N_com_fixguild_account_mapper_SysRoleMenuMapper
    N_com_fixguild_account_service_tenant_impl_TenantRoleServiceImpl --> N_com_fixguild_account_mapper_SysUserRoleMapper
    N_com_fixguild_account_service_tenant_impl_TenantUserServiceImpl -.实现.-> N_com_fixguild_account_service_tenant_TenantUserService
    N_com_fixguild_account_service_tenant_impl_TenantUserServiceImpl --> N_com_fixguild_account_mapper_SysUserMapper
    N_com_fixguild_account_service_tenant_impl_TenantUserServiceImpl --> N_com_fixguild_account_mapper_SysUserRoleMapper
    N_com_fixguild_account_service_tenant_impl_TenantUserServiceImpl --> N_com_fixguild_account_mapper_SysRoleMapper
    N_com_fixguild_account_service_tenant_impl_TenantUserServiceImpl --> N_com_fixguild_account_mapper_SysTenantMapper
    N_com_fixguild_account_service_tenant_impl_TenantUserServiceImpl --> N_com_fixguild_account_security_LoginAttemptGuard
    N_com_fixguild_account_service_tenant_impl_TenantUserServiceImpl -->|静态调用| N_com_fixguild_account_support_AccountCredentialGenerator
    style N_com_fixguild_account_controller_tenant_TenantMenuController fill:#dbeafe,stroke:#2563eb,color:#1e3a8a
    style N_com_fixguild_account_controller_tenant_TenantRoleController fill:#dbeafe,stroke:#2563eb,color:#1e3a8a
    style N_com_fixguild_account_controller_tenant_TenantUserController fill:#dbeafe,stroke:#2563eb,color:#1e3a8a
    style N_com_fixguild_account_mapper_SysMenuMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_account_mapper_SysRoleMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_account_mapper_SysRoleMenuMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_account_mapper_SysTenantMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_account_mapper_SysUserMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_account_mapper_SysUserRoleMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_account_security_LoginAttemptGuard fill:#ffedd5,stroke:#ea580c,color:#9a3412
    style N_com_fixguild_account_service_tenant_TenantMenuService fill:#ede9fe,stroke:#7c3aed,color:#4c1d95
    style N_com_fixguild_account_service_tenant_TenantRoleService fill:#ede9fe,stroke:#7c3aed,color:#4c1d95
    style N_com_fixguild_account_service_tenant_TenantUserService fill:#ede9fe,stroke:#7c3aed,color:#4c1d95
    style N_com_fixguild_account_service_tenant_impl_TenantMenuServiceImpl fill:#f3e8ff,stroke:#6d28d9,color:#3b0764
    style N_com_fixguild_account_service_tenant_impl_TenantRoleServiceImpl fill:#f3e8ff,stroke:#6d28d9,color:#3b0764
    style N_com_fixguild_account_service_tenant_impl_TenantUserServiceImpl fill:#f3e8ff,stroke:#6d28d9,color:#3b0764
```

### 3.5 工单核心领域模型与状态机（core 模块）

M3 工单核心基础骨架：包含 WorkOrderStatus 与 WorkOrderAction 状态机枚举及 9 张核心业务表的 Mapper → Entity 映射（后续新增 Controller/Service 后重跑脚本即自动纳入）。

```mermaid
flowchart LR
    N_com_fixguild_core_enums_WorkOrderAction["WorkOrderAction\n工单状态动作"]
    N_com_fixguild_core_enums_WorkOrderStatus["WorkOrderStatus\n工单状态"]
    N_com_fixguild_core_entity_CustomerEntity[("CustomerEntity\n客户档案 customer")]
    N_com_fixguild_core_entity_EquipmentEntity[("EquipmentEntity\n设备档案 equipment")]
    N_com_fixguild_core_entity_TechnicianEntity[("TechnicianEntity\n技师档案 technician")]
    N_com_fixguild_core_entity_WorkOrderAttachmentEntity[("WorkOrderAttachmentEntity\n工单附件元数据 work_or…")]
    N_com_fixguild_core_entity_WorkOrderCommandEntity[("WorkOrderCommandEntity\n工单请求幂等记录 work_o…")]
    N_com_fixguild_core_entity_WorkOrderDispatchEntity[("WorkOrderDispatchEntity\n派工记录 work_order…")]
    N_com_fixguild_core_entity_WorkOrderEntity[("WorkOrderEntity\n工单 work_order")]
    N_com_fixguild_core_entity_WorkOrderLogEntity[("WorkOrderLogEntity\n工单日志 work_order…")]
    N_com_fixguild_core_entity_WorkOrderSeqEntity[("WorkOrderSeqEntity\n工单号数据库序列 work_o…")]
    N_com_fixguild_core_mapper_CustomerMapper[("CustomerMapper\n客户档案 Mapper")]
    N_com_fixguild_core_mapper_EquipmentMapper[("EquipmentMapper\n设备档案 Mapper")]
    N_com_fixguild_core_mapper_TechnicianMapper[("TechnicianMapper\n技师档案 Mapper")]
    N_com_fixguild_core_mapper_WorkOrderAttachmentMapper[("WorkOrderAttachmentMapper\n工单附件 Mapper")]
    N_com_fixguild_core_mapper_WorkOrderCommandMapper[("WorkOrderCommandMapper\n工单请求幂等记录 Mapper")]
    N_com_fixguild_core_mapper_WorkOrderDispatchMapper[("WorkOrderDispatchMapper\n派工记录 Mapper")]
    N_com_fixguild_core_mapper_WorkOrderLogMapper[("WorkOrderLogMapper\n工单日志 Mapper")]
    N_com_fixguild_core_mapper_WorkOrderMapper[("WorkOrderMapper\n工单 Mapper")]
    N_com_fixguild_core_mapper_WorkOrderSeqMapper[("WorkOrderSeqMapper\n工单号序列 Mapper")]
    N_com_fixguild_core_enums_WorkOrderAction --> N_com_fixguild_core_enums_WorkOrderStatus
    N_com_fixguild_core_enums_WorkOrderStatus -->|静态调用| N_com_fixguild_core_enums_WorkOrderAction
    N_com_fixguild_core_mapper_CustomerMapper -->|映射/继承| N_com_fixguild_core_entity_CustomerEntity
    N_com_fixguild_core_mapper_EquipmentMapper -->|映射/继承| N_com_fixguild_core_entity_EquipmentEntity
    N_com_fixguild_core_mapper_TechnicianMapper -->|映射/继承| N_com_fixguild_core_entity_TechnicianEntity
    N_com_fixguild_core_mapper_WorkOrderAttachmentMapper -->|映射/继承| N_com_fixguild_core_entity_WorkOrderAttachmentEntity
    N_com_fixguild_core_mapper_WorkOrderCommandMapper -->|映射/继承| N_com_fixguild_core_entity_WorkOrderCommandEntity
    N_com_fixguild_core_mapper_WorkOrderDispatchMapper -->|映射/继承| N_com_fixguild_core_entity_WorkOrderDispatchEntity
    N_com_fixguild_core_mapper_WorkOrderLogMapper -->|映射/继承| N_com_fixguild_core_entity_WorkOrderLogEntity
    N_com_fixguild_core_mapper_WorkOrderMapper -->|映射/继承| N_com_fixguild_core_entity_WorkOrderEntity
    N_com_fixguild_core_mapper_WorkOrderSeqMapper -->|映射/继承| N_com_fixguild_core_entity_WorkOrderSeqEntity
    style N_com_fixguild_core_entity_CustomerEntity fill:#ecfdf5,stroke:#047857,color:#064e3b
    style N_com_fixguild_core_entity_EquipmentEntity fill:#ecfdf5,stroke:#047857,color:#064e3b
    style N_com_fixguild_core_entity_TechnicianEntity fill:#ecfdf5,stroke:#047857,color:#064e3b
    style N_com_fixguild_core_entity_WorkOrderAttachmentEntity fill:#ecfdf5,stroke:#047857,color:#064e3b
    style N_com_fixguild_core_entity_WorkOrderCommandEntity fill:#ecfdf5,stroke:#047857,color:#064e3b
    style N_com_fixguild_core_entity_WorkOrderDispatchEntity fill:#ecfdf5,stroke:#047857,color:#064e3b
    style N_com_fixguild_core_entity_WorkOrderEntity fill:#ecfdf5,stroke:#047857,color:#064e3b
    style N_com_fixguild_core_entity_WorkOrderLogEntity fill:#ecfdf5,stroke:#047857,color:#064e3b
    style N_com_fixguild_core_entity_WorkOrderSeqEntity fill:#ecfdf5,stroke:#047857,color:#064e3b
    style N_com_fixguild_core_mapper_CustomerMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_core_mapper_EquipmentMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_core_mapper_TechnicianMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_core_mapper_WorkOrderAttachmentMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_core_mapper_WorkOrderCommandMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_core_mapper_WorkOrderDispatchMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_core_mapper_WorkOrderLogMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_core_mapper_WorkOrderMapper fill:#d1fae5,stroke:#059669,color:#065f46
    style N_com_fixguild_core_mapper_WorkOrderSeqMapper fill:#d1fae5,stroke:#059669,color:#065f46
```

---

## L4. 全量文件职责与依赖索引表

> 覆盖全部主代码文件（点击文件名可直接跳转源码）；「主要调用 / 依赖」优先列出注入、实现、继承、静态调用与核心引用。

### 模块：`web` — web（启动与聚合）（3 个文件）

#### 包 `com.fixguild.web`

> Web 启动模块根包：Spring Boot 启动入口与组件/Mapper 扫描装配

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [WebApplication.java](../../web/src/main/java/com/fixguild/web/WebApplication.java) | 启动入口 | 应用启动入口 | `TraceIdFilter`(运行时)、`SaTokenConfig`(运行时)、`MyBatisFlexConfig`(运行时)、`OpenApiConfig`(运行时) | — |

#### 包 `com.fixguild.web.controller`

> 公共 Web 接口：健康检查探针与 Swagger 旧版路径兼容跳转

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [DocRedirectController.java](../../web/src/main/java/com/fixguild/web/controller/DocRedirectController.java) | Controller | 兼容原项目的 /doc.html 访问习惯（1 个接口） | — | `AuthWhitelist`(运行时) |
| [HealthController.java](../../web/src/main/java/com/fixguild/web/controller/HealthController.java) | Controller | 公共健康检查接口（1 个接口） | `CommonResponse` | `AuthWhitelist`(运行时) |

### 模块：`account` — account（账号与权限）（78 个文件）

#### 包 `com.fixguild.account.controller.common`

> 登录态公共接口：当前用户信息、权限菜单树、退出登录与修改密码

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [CurrentUserController.java](../../account/src/main/java/com/fixguild/account/controller/common/CurrentUserController.java) | Controller | 当前登录用户接口（4 个接口） | `AuthService`、`CurrentUserService`、`LoginContext`、等共 11 项 | `SaTokenAuthInterceptor`(运行时) |

#### 包 `com.fixguild.account.controller.platform`

> 平台端控制器：平台管理员登录与租户分页/新增/编辑/详情/启停

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [PlatformLoginController.java](../../account/src/main/java/com/fixguild/account/controller/platform/PlatformLoginController.java) | Controller | 平台端登录接口（1 个接口） | `LoginService`、`LoginClientInfo`、等共 5 项 | `AuthWhitelist`(运行时) |
| [PlatformTenantController.java](../../account/src/main/java/com/fixguild/account/controller/platform/PlatformTenantController.java) | Controller | 平台端租户管理接口（5 个接口） | `PlatformTenantService`、等共 10 项 | `SaTokenConfig`(AOP) |

#### 包 `com.fixguild.account.controller.technician`

> 技师端控制器：技师登录入口

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [TechnicianLoginController.java](../../account/src/main/java/com/fixguild/account/controller/technician/TechnicianLoginController.java) | Controller | 技师端登录接口（1 个接口） | `LoginService`、`LoginClientInfo`、等共 5 项 | `AuthWhitelist`(运行时) |

#### 包 `com.fixguild.account.controller.tenant`

> 租户端控制器：租户登录及本租户内用户、角色、菜单管理接口

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [TenantLoginController.java](../../account/src/main/java/com/fixguild/account/controller/tenant/TenantLoginController.java) | Controller | 租户端登录接口（1 个接口） | `LoginService`、`LoginClientInfo`、等共 5 项 | `AuthWhitelist`(运行时) |
| [TenantMenuController.java](../../account/src/main/java/com/fixguild/account/controller/tenant/TenantMenuController.java) | Controller | 租户端菜单管理接口（1 个接口） | `TenantMenuService`、等共 4 项 | `SaTokenConfig`(AOP) |
| [TenantRoleController.java](../../account/src/main/java/com/fixguild/account/controller/tenant/TenantRoleController.java) | Controller | 租户端角色管理接口（5 个接口） | `TenantRoleService`、等共 9 项 | `SaTokenConfig`(AOP) |
| [TenantUserController.java](../../account/src/main/java/com/fixguild/account/controller/tenant/TenantUserController.java) | Controller | 租户端用户管理接口（6 个接口） | `TenantUserService`、等共 12 项 | `SaTokenConfig`(AOP) |

#### 包 `com.fixguild.account.dto`

> 账号域内部传输对象：客户端 IP 与 User-Agent 等请求元信息

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [LoginClientInfo.java](../../account/src/main/java/com/fixguild/account/dto/LoginClientInfo.java) | VO / DTO | 登录请求的客户端信息 | — | `PlatformLoginController`、`TechnicianLoginController`、`TenantLoginController`、等共 7 项 |

#### 包 `com.fixguild.account.entity`

> 账号域数据库实体：映射 sys_tenant / sys_user / sys_role / sys_menu / sys_login_log 等表

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [SysLoginLogEntity.java](../../account/src/main/java/com/fixguild/account/entity/SysLoginLogEntity.java) | Entity | 登录日志表 sys_login_log（表 `sys_login_log`） | — | `SysLoginLogMapper`(继承/映射)、等共 2 项 |
| [SysMenuEntity.java](../../account/src/main/java/com/fixguild/account/entity/SysMenuEntity.java) | Entity | 菜单/权限表 sys_menu（表 `sys_menu`） | `BaseEntity`(继承/映射) | `SysMenuMapper`(继承/映射)、等共 6 项 |
| [SysRoleEntity.java](../../account/src/main/java/com/fixguild/account/entity/SysRoleEntity.java) | Entity | 角色表 sys_role（表 `sys_role`） | `TenantEntity`(继承/映射) | `SysRoleMapper`(继承/映射)、等共 5 项 |
| [SysRoleMenuEntity.java](../../account/src/main/java/com/fixguild/account/entity/SysRoleMenuEntity.java) | Entity | 角色菜单关联表 sys_role_menu（表 `sys_role_menu`） | — | `SysRoleMenuMapper`(继承/映射)、等共 4 项 |
| [SysTenantEntity.java](../../account/src/main/java/com/fixguild/account/entity/SysTenantEntity.java) | Entity | 租户表 sys_tenant（表 `sys_tenant`） | `BaseEntity`(继承/映射) | `SysTenantMapper`(继承/映射)、等共 4 项 |
| [SysUserEntity.java](../../account/src/main/java/com/fixguild/account/entity/SysUserEntity.java) | Entity | 用户表 sys_user（表 `sys_user`） | `TenantEntity`(继承/映射) | `SysUserMapper`(继承/映射)、等共 10 项 |
| [SysUserRoleEntity.java](../../account/src/main/java/com/fixguild/account/entity/SysUserRoleEntity.java) | Entity | 用户角色关联表 sys_user_role（表 `sys_user_role`） | — | `SysUserRoleMapper`(继承/映射)、等共 5 项 |

#### 包 `com.fixguild.account.enums`

> 账号域枚举：数据权限范围（DataScope）、登录方式（LoginType）、菜单类型（MenuType）

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [DataScope.java](../../account/src/main/java/com/fixguild/account/enums/DataScope.java) | 枚举/基类/异常 | 角色数据范围 | — | `TenantProvisionServiceImpl`、`TenantRoleServiceImpl` |
| [LoginType.java](../../account/src/main/java/com/fixguild/account/enums/LoginType.java) | 枚举/基类/异常 | 登录方式 | — | `LoginRecordServiceImpl` |
| [MenuType.java](../../account/src/main/java/com/fixguild/account/enums/MenuType.java) | 枚举/基类/异常 | 菜单节点类型 | — | `MenuTreeBuilder` |

#### 包 `com.fixguild.account.mapper`

> 账号域数据访问层（MyBatis-Flex BaseMapper）：租户/用户/角色/菜单/关联与登录日志表

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [SysLoginLogMapper.java](../../account/src/main/java/com/fixguild/account/mapper/SysLoginLogMapper.java) | Mapper | 登录日志 Mapper | `SysLoginLogEntity`(继承/映射) | `LoginRecordServiceImpl` |
| [SysMenuMapper.java](../../account/src/main/java/com/fixguild/account/mapper/SysMenuMapper.java) | Mapper | 菜单/权限 Mapper | `SysMenuEntity`(继承/映射) | `AuthServiceImpl`、`TenantMenuServiceImpl`、`TenantProvisionServiceImpl`、`TenantRoleServiceImpl` |
| [SysRoleMapper.java](../../account/src/main/java/com/fixguild/account/mapper/SysRoleMapper.java) | Mapper | 角色 Mapper | `SysRoleEntity`(继承/映射) | `AuthServiceImpl`、`TenantProvisionServiceImpl`、`TenantRoleServiceImpl`、`TenantUserServiceImpl` |
| [SysRoleMenuMapper.java](../../account/src/main/java/com/fixguild/account/mapper/SysRoleMenuMapper.java) | Mapper | 角色菜单 Mapper | `SysRoleMenuEntity`(继承/映射) | `AuthServiceImpl`、`TenantProvisionServiceImpl`、`TenantRoleServiceImpl` |
| [SysTenantMapper.java](../../account/src/main/java/com/fixguild/account/mapper/SysTenantMapper.java) | Mapper | 租户表 Mapper | `SysTenantEntity`(继承/映射) | `LoginServiceImpl`、`PlatformTenantServiceImpl`、`TenantUserServiceImpl` |
| [SysUserMapper.java](../../account/src/main/java/com/fixguild/account/mapper/SysUserMapper.java) | Mapper | 用户 Mapper | `SysUserEntity`(继承/映射) | `AuthServiceImpl`、`LoginRecordServiceImpl`、`LoginServiceImpl`、`CurrentUserServiceImpl`、`PlatformTenantServiceImpl`、等共 6 项 |
| [SysUserRoleMapper.java](../../account/src/main/java/com/fixguild/account/mapper/SysUserRoleMapper.java) | Mapper | 用户角色 Mapper | `SysUserRoleEntity`(继承/映射) | `AuthServiceImpl`、`TenantProvisionServiceImpl`、`TenantRoleServiceImpl`、`TenantUserServiceImpl` |

#### 包 `com.fixguild.account.param`

> 账号域接口入参：带 Jakarta Validation 校验规则的查询、创建、编辑、状态变更参数

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [CurrentUserPasswordChangeParam.java](../../account/src/main/java/com/fixguild/account/param/CurrentUserPasswordChangeParam.java) | Param 入参 | 修改密码参数 | — | `CurrentUserController`、`CurrentUserService`、`CurrentUserServiceImpl` |
| [PlatformLoginParam.java](../../account/src/main/java/com/fixguild/account/param/PlatformLoginParam.java) | Param 入参 | 平台端登录参数 | — | `PlatformLoginController`、`LoginService`、`LoginServiceImpl` |
| [PlatformTenantCreateParam.java](../../account/src/main/java/com/fixguild/account/param/PlatformTenantCreateParam.java) | Param 入参 | 新增租户参数 | — | `PlatformTenantController`、`PlatformTenantService`、`PlatformTenantServiceImpl` |
| [PlatformTenantPageParam.java](../../account/src/main/java/com/fixguild/account/param/PlatformTenantPageParam.java) | Param 入参 | 租户分页查询参数 | `PageParam`(继承/映射) | `PlatformTenantController`、`PlatformTenantService`、`PlatformTenantServiceImpl` |
| [PlatformTenantStatusParam.java](../../account/src/main/java/com/fixguild/account/param/PlatformTenantStatusParam.java) | Param 入参 | 租户启停参数 | `PlatformTenantUidParam`(继承/映射) | `PlatformTenantController` |
| [PlatformTenantUidParam.java](../../account/src/main/java/com/fixguild/account/param/PlatformTenantUidParam.java) | Param 入参 | 仅包含租户业务 ID 的通用参数 | — | `PlatformTenantStatusParam`(继承/映射)、`PlatformTenantUpdateParam`(继承/映射)、等共 3 项 |
| [PlatformTenantUpdateParam.java](../../account/src/main/java/com/fixguild/account/param/PlatformTenantUpdateParam.java) | Param 入参 | 编辑租户参数 | `PlatformTenantUidParam`(继承/映射) | `PlatformTenantController`、`PlatformTenantService`、`PlatformTenantServiceImpl` |
| [TechnicianLoginParam.java](../../account/src/main/java/com/fixguild/account/param/TechnicianLoginParam.java) | Param 入参 | 技师端登录参数 | — | `TechnicianLoginController`、`LoginService`、`LoginServiceImpl` |
| [TenantLoginParam.java](../../account/src/main/java/com/fixguild/account/param/TenantLoginParam.java) | Param 入参 | 租户端登录参数 | — | `TenantLoginController`、`LoginService`、`LoginServiceImpl` |
| [TenantRoleCreateParam.java](../../account/src/main/java/com/fixguild/account/param/TenantRoleCreateParam.java) | Param 入参 | 新增角色参数 | — | `TenantRoleController`、`TenantRoleService`、`TenantRoleServiceImpl` |
| [TenantRoleMenusParam.java](../../account/src/main/java/com/fixguild/account/param/TenantRoleMenusParam.java) | Param 入参 | 角色菜单分配参数 | — | `TenantRoleController`、`TenantRoleService`、`TenantRoleServiceImpl` |
| [TenantRolePageParam.java](../../account/src/main/java/com/fixguild/account/param/TenantRolePageParam.java) | Param 入参 | 角色分页查询参数 | `PageParam`(继承/映射) | `TenantRoleController`、`TenantRoleService`、`TenantRoleServiceImpl` |
| [TenantRoleUpdateParam.java](../../account/src/main/java/com/fixguild/account/param/TenantRoleUpdateParam.java) | Param 入参 | 编辑角色参数 | — | `TenantRoleController`、`TenantRoleService`、`TenantRoleServiceImpl` |
| [TenantUidParam.java](../../account/src/main/java/com/fixguild/account/param/TenantUidParam.java) | Param 入参 | 租户端按业务 ID 操作的通用参数 | — | `TenantRoleController`、`TenantUserController`、`TenantRoleService`、`TenantUserService`、`TenantRoleServiceImpl`、等共 6 项 |
| [TenantUserCreateParam.java](../../account/src/main/java/com/fixguild/account/param/TenantUserCreateParam.java) | Param 入参 | 新增租户用户参数 | — | `TenantUserController`、`TenantUserService`、`TenantUserServiceImpl` |
| [TenantUserPageParam.java](../../account/src/main/java/com/fixguild/account/param/TenantUserPageParam.java) | Param 入参 | 租户用户分页查询参数 | `PageParam`(继承/映射) | `TenantUserController`、`TenantUserService`、`TenantUserServiceImpl` |
| [TenantUserResetPasswordParam.java](../../account/src/main/java/com/fixguild/account/param/TenantUserResetPasswordParam.java) | Param 入参 | 重置租户用户密码参数 | — | `TenantUserController`、`TenantUserService`、`TenantUserServiceImpl` |
| [TenantUserStatusParam.java](../../account/src/main/java/com/fixguild/account/param/TenantUserStatusParam.java) | Param 入参 | 租户用户启停参数 | — | `TenantUserController`、`TenantUserService`、`TenantUserServiceImpl` |
| [TenantUserUpdateParam.java](../../account/src/main/java/com/fixguild/account/param/TenantUserUpdateParam.java) | Param 入参 | 编辑租户用户参数 | — | `TenantUserController`、`TenantUserService`、`TenantUserServiceImpl` |

#### 包 `com.fixguild.account.security`

> 安全扩展组件：Sa-Token StpInterface 权限回调实现与登录失败防爆破锁定器

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [LoginAttemptGuard.java](../../account/src/main/java/com/fixguild/account/security/LoginAttemptGuard.java) | Security 安全 | 登录失败锁定 | `ClientCode` | `LoginServiceImpl`、`CurrentUserServiceImpl`、`TenantUserServiceImpl` |
| [StpInterfaceImpl.java](../../account/src/main/java/com/fixguild/account/security/StpInterfaceImpl.java) | Security 安全 | Sa-Token 权限数据提供者 | `AuthService`、`LoginContext`、等共 3 项 | `SaTokenConfig`(运行时) |

#### 包 `com.fixguild.account.service.auth`

> 认证鉴权服务接口：三端登录、登录日志记录与 RBAC 权限快照查询

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [AuthService.java](../../account/src/main/java/com/fixguild/account/service/auth/AuthService.java) | Service 接口 | 登录用户权限查询服务 | `UserAuthVO`、`UserInfoVO`、`LoginUser`、`BusinessException` | `CurrentUserController`、`StpInterfaceImpl`、`AuthServiceImpl`(实现) |
| [LoginRecordService.java](../../account/src/main/java/com/fixguild/account/service/auth/LoginRecordService.java) | Service 接口 | 登录结果记录服务 | `LoginClientInfo`、`SysUserEntity`、`ClientCode` | `LoginServiceImpl`、`LoginRecordServiceImpl`(实现) |
| [LoginService.java](../../account/src/main/java/com/fixguild/account/service/auth/LoginService.java) | Service 接口 | 登录服务 | `LoginClientInfo`、`PlatformLoginParam`、`TechnicianLoginParam`、`TenantLoginParam`、`LoginVO`、等共 6 项 | `PlatformLoginController`、`TechnicianLoginController`、`TenantLoginController`、`LoginServiceImpl`(实现) |

#### 包 `com.fixguild.account.service.auth.impl`

> 认证鉴权服务实现：密码校验、锁定防护、Sa-Token 会话写入与 RBAC 链路查询

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [AuthServiceImpl.java](../../account/src/main/java/com/fixguild/account/service/auth/impl/AuthServiceImpl.java) | Service 实现 | 登录用户权限查询服务实现 | `SysUserMapper`、`SysUserRoleMapper`、`SysRoleMapper`、`SysRoleMenuMapper`、`SysMenuMapper`、等共 19 项 | — |
| [LoginRecordServiceImpl.java](../../account/src/main/java/com/fixguild/account/service/auth/impl/LoginRecordServiceImpl.java) | Service 实现 | 登录结果记录服务实现 | `SysUserMapper`、`SysLoginLogMapper`、`LoginRecordService`(实现)、等共 8 项 | — |
| [LoginServiceImpl.java](../../account/src/main/java/com/fixguild/account/service/auth/impl/LoginServiceImpl.java) | Service 实现 | 登录服务实现 | `SysUserMapper`、`SysTenantMapper`、`LoginAttemptGuard`、`LoginRecordService`、`LoginService`(实现)、等共 19 项 | — |

#### 包 `com.fixguild.account.service.common`

> 当前登录用户账号服务接口：自助改密等通用账号能力

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [CurrentUserService.java](../../account/src/main/java/com/fixguild/account/service/common/CurrentUserService.java) | Service 接口 | 用户账号服务 | `CurrentUserPasswordChangeParam`、`LoginUser`、`BusinessException` | `CurrentUserController`、`CurrentUserServiceImpl`(实现) |

#### 包 `com.fixguild.account.service.common.impl`

> 当前登录用户账号服务实现：旧密码校验、BCrypt 更新与失败计数清理

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [CurrentUserServiceImpl.java](../../account/src/main/java/com/fixguild/account/service/common/impl/CurrentUserServiceImpl.java) | Service 实现 | 用户账号服务实现 | `SysUserMapper`、`LoginAttemptGuard`、`CurrentUserService`(实现)、`AccountCredentialGenerator`、等共 11 项 | — |

#### 包 `com.fixguild.account.service.platform`

> 平台端管理服务接口：平台租户生命周期管理

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [PlatformTenantService.java](../../account/src/main/java/com/fixguild/account/service/platform/PlatformTenantService.java) | Service 接口 | 租户管理服务 | `PlatformTenantCreateParam`、`PlatformTenantPageParam`、`PlatformTenantUpdateParam`、`PlatformTenantCreateVO`、`PlatformTenantVO`、等共 7 项 | `PlatformTenantController`、`PlatformTenantServiceImpl`(实现) |

#### 包 `com.fixguild.account.service.platform.impl`

> 平台端管理服务实现：租户 CRUD、开户跨租户初始化管理员与手机号脱敏

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [PlatformTenantServiceImpl.java](../../account/src/main/java/com/fixguild/account/service/platform/impl/PlatformTenantServiceImpl.java) | Service 实现 | 租户管理服务实现（`@IgnoreTenant`） | `SysTenantMapper`、`SysUserMapper`、`TenantProvisionService`、`PlatformTenantService`(实现)、`AccountCredentialGenerator`、等共 18 项 | `IgnoreTenantAspect`(AOP) |

#### 包 `com.fixguild.account.service.tenant`

> 租户端业务服务接口：新租户自动初始化、用户管理、角色与菜单绑定

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [TenantMenuService.java](../../account/src/main/java/com/fixguild/account/service/tenant/TenantMenuService.java) | Service 接口 | 菜单查询服务 | `MenuTreeVO` | `TenantMenuController`、`TenantMenuServiceImpl`(实现) |
| [TenantProvisionService.java](../../account/src/main/java/com/fixguild/account/service/tenant/TenantProvisionService.java) | Service 接口 | 租户开通初始化服务 | `SysUserEntity` | `PlatformTenantServiceImpl`、`TenantProvisionServiceImpl`(实现) |
| [TenantRoleService.java](../../account/src/main/java/com/fixguild/account/service/tenant/TenantRoleService.java) | Service 接口 | 租户端角色管理服务 | `TenantRoleCreateParam`、`TenantRoleMenusParam`、`TenantRolePageParam`、`TenantRoleUpdateParam`、`TenantUidParam`、等共 8 项 | `TenantRoleController`、`TenantRoleServiceImpl`(实现) |
| [TenantUserService.java](../../account/src/main/java/com/fixguild/account/service/tenant/TenantUserService.java) | Service 接口 | 租户端用户管理服务 | `TenantUserCreateParam`、`TenantUserPageParam`、`TenantUserResetPasswordParam`、`TenantUserStatusParam`、`TenantUserUpdateParam`、等共 11 项 | `TenantUserController`、`TenantUserServiceImpl`(实现) |

#### 包 `com.fixguild.account.service.tenant.impl`

> 租户端业务服务实现：租户内用户/角色/菜单 CRUD、上限校验与防误删最后管理员

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [TenantMenuServiceImpl.java](../../account/src/main/java/com/fixguild/account/service/tenant/impl/TenantMenuServiceImpl.java) | Service 实现 | 菜单查询服务实现 | `SysMenuMapper`、`TenantMenuService`(实现)、`MenuTreeBuilder`、等共 6 项 | — |
| [TenantProvisionServiceImpl.java](../../account/src/main/java/com/fixguild/account/service/tenant/impl/TenantProvisionServiceImpl.java) | Service 实现 | 租户开通初始化服务实现（`@IgnoreTenant`） | `SysRoleMapper`、`SysMenuMapper`、`SysUserRoleMapper`、`SysRoleMenuMapper`、`TenantProvisionService`(实现)、等共 19 项 | `IgnoreTenantAspect`(AOP) |
| [TenantRoleServiceImpl.java](../../account/src/main/java/com/fixguild/account/service/tenant/impl/TenantRoleServiceImpl.java) | Service 实现 | 租户端角色管理服务实现 | `SysRoleMapper`、`SysMenuMapper`、`SysRoleMenuMapper`、`SysUserRoleMapper`、`TenantRoleService`(实现)、等共 24 项 | — |
| [TenantUserServiceImpl.java](../../account/src/main/java/com/fixguild/account/service/tenant/impl/TenantUserServiceImpl.java) | Service 实现 | 租户端用户管理服务实现 | `SysUserMapper`、`SysUserRoleMapper`、`SysRoleMapper`、`SysTenantMapper`、`LoginAttemptGuard`、等共 28 项 | — |

#### 包 `com.fixguild.account.support`

> 账号域辅助工具：BCrypt/初始密码/用户编码生成、菜单树构建与内置角色常量

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [AccountCredentialGenerator.java](../../account/src/main/java/com/fixguild/account/support/AccountCredentialGenerator.java) | Support 工具 | 账号凭据生成工具 | — | `LoginServiceImpl`、`CurrentUserServiceImpl`、`PlatformTenantServiceImpl`、`TenantUserServiceImpl` |
| [MenuTreeBuilder.java](../../account/src/main/java/com/fixguild/account/support/MenuTreeBuilder.java) | Support 工具 | 菜单树构建器 | `SysMenuEntity`、`MenuType`、`MenuTreeVO` | `AuthServiceImpl`、`TenantMenuServiceImpl` |
| [RoleConstants.java](../../account/src/main/java/com/fixguild/account/support/RoleConstants.java) | Support 工具 | 内置角色编码常量 | — | `TenantProvisionServiceImpl`、`TenantUserServiceImpl` |

#### 包 `com.fixguild.account.vo`

> 账号域接口出参：脱敏与字段裁剪后的视图对象，避免 Entity 直接暴露

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [LoginVO.java](../../account/src/main/java/com/fixguild/account/vo/LoginVO.java) | VO / DTO | 登录结果 | `UserInfoVO` | `PlatformLoginController`、`TechnicianLoginController`、`TenantLoginController`、`LoginService`、`LoginServiceImpl` |
| [MenuTreeVO.java](../../account/src/main/java/com/fixguild/account/vo/MenuTreeVO.java) | VO / DTO | 权限菜单树节点 | — | `TenantMenuController`、`AuthServiceImpl`、`TenantMenuService`、`TenantMenuServiceImpl`、`MenuTreeBuilder`、等共 6 项 |
| [PlatformTenantCreateVO.java](../../account/src/main/java/com/fixguild/account/vo/PlatformTenantCreateVO.java) | VO / DTO | 新增租户结果 | — | `PlatformTenantController`、`PlatformTenantService`、`PlatformTenantServiceImpl` |
| [PlatformTenantVO.java](../../account/src/main/java/com/fixguild/account/vo/PlatformTenantVO.java) | VO / DTO | 租户信息出参 | — | `PlatformTenantController`、`PlatformTenantService`、`PlatformTenantServiceImpl` |
| [TenantRoleVO.java](../../account/src/main/java/com/fixguild/account/vo/TenantRoleVO.java) | VO / DTO | 角色信息出参 | — | `TenantRoleController`、`TenantRoleService`、`TenantRoleServiceImpl` |
| [TenantUserCreateVO.java](../../account/src/main/java/com/fixguild/account/vo/TenantUserCreateVO.java) | VO / DTO | 新增租户用户结果 | — | `TenantUserController`、`TenantUserService`、`TenantUserServiceImpl` |
| [TenantUserResetPasswordVO.java](../../account/src/main/java/com/fixguild/account/vo/TenantUserResetPasswordVO.java) | VO / DTO | 重置租户用户密码结果 | — | `TenantUserController`、`TenantUserService`、`TenantUserServiceImpl` |
| [TenantUserVO.java](../../account/src/main/java/com/fixguild/account/vo/TenantUserVO.java) | VO / DTO | 租户用户信息出参 | — | `TenantUserController`、`TenantUserService`、`TenantUserServiceImpl` |
| [UserAuthVO.java](../../account/src/main/java/com/fixguild/account/vo/UserAuthVO.java) | VO / DTO | 当前用户权限信息 | `MenuTreeVO` | `CurrentUserController`、`AuthService`、`AuthServiceImpl` |
| [UserInfoVO.java](../../account/src/main/java/com/fixguild/account/vo/UserInfoVO.java) | VO / DTO | 当前登录用户信息 | — | `CurrentUserController`、`AuthService`、`AuthServiceImpl`、`LoginServiceImpl`、`LoginVO` |

### 模块：`core` — core（工单核心）（20 个文件）

#### 包 `com.fixguild.core.entity`

> 工单核心域实体：客户、设备、技师、工单主表、派工单、操作日志、附件、序号与幂等指令表

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [CustomerEntity.java](../../core/src/main/java/com/fixguild/core/entity/CustomerEntity.java) | Entity | 客户档案 customer（表 `customer`） | `TenantEntity`(继承/映射) | `CustomerMapper`(继承/映射) |
| [EquipmentEntity.java](../../core/src/main/java/com/fixguild/core/entity/EquipmentEntity.java) | Entity | 设备档案 equipment（表 `equipment`） | `TenantEntity`(继承/映射) | `EquipmentMapper`(继承/映射) |
| [TechnicianEntity.java](../../core/src/main/java/com/fixguild/core/entity/TechnicianEntity.java) | Entity | 技师档案 technician（表 `technician`） | `TenantEntity`(继承/映射) | `TechnicianMapper`(继承/映射) |
| [WorkOrderAttachmentEntity.java](../../core/src/main/java/com/fixguild/core/entity/WorkOrderAttachmentEntity.java) | Entity | 工单附件元数据 work_order_attachment（表 `work_order_attachment`） | — | `WorkOrderAttachmentMapper`(继承/映射) |
| [WorkOrderCommandEntity.java](../../core/src/main/java/com/fixguild/core/entity/WorkOrderCommandEntity.java) | Entity | 工单请求幂等记录 work_order_command（表 `work_order_command`） | — | `WorkOrderCommandMapper`(继承/映射) |
| [WorkOrderDispatchEntity.java](../../core/src/main/java/com/fixguild/core/entity/WorkOrderDispatchEntity.java) | Entity | 派工记录 work_order_dispatch（表 `work_order_dispatch`） | `TenantEntity`(继承/映射) | `WorkOrderDispatchMapper`(继承/映射) |
| [WorkOrderEntity.java](../../core/src/main/java/com/fixguild/core/entity/WorkOrderEntity.java) | Entity | 工单 work_order（表 `work_order`） | `TenantEntity`(继承/映射) | `WorkOrderMapper`(继承/映射) |
| [WorkOrderLogEntity.java](../../core/src/main/java/com/fixguild/core/entity/WorkOrderLogEntity.java) | Entity | 工单日志 work_order_log（表 `work_order_log`） | — | `WorkOrderLogMapper`(继承/映射) |
| [WorkOrderSeqEntity.java](../../core/src/main/java/com/fixguild/core/entity/WorkOrderSeqEntity.java) | Entity | 工单号数据库序列 work_order_seq（表 `work_order_seq`） | — | `WorkOrderSeqMapper`(继承/映射) |

#### 包 `com.fixguild.core.enums`

> 工单核心枚举与状态机：WorkOrderStatus 与 WorkOrderAction 统一约束合法状态流转

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [WorkOrderAction.java](../../core/src/main/java/com/fixguild/core/enums/WorkOrderAction.java) | 枚举/基类/异常 | 工单状态动作 | `ErrorCode`、`BusinessException`、`WorkOrderStatus` | `WorkOrderStatus` |
| [WorkOrderStatus.java](../../core/src/main/java/com/fixguild/core/enums/WorkOrderStatus.java) | 枚举/基类/异常 | 工单状态 | `WorkOrderAction`、等共 2 项 | `WorkOrderAction` |

#### 包 `com.fixguild.core.mapper`

> 工单核心域数据访问层（MyBatis-Flex BaseMapper）：对应 9 张工单核心业务表

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [CustomerMapper.java](../../core/src/main/java/com/fixguild/core/mapper/CustomerMapper.java) | Mapper | 客户档案 Mapper | `CustomerEntity`(继承/映射) | — |
| [EquipmentMapper.java](../../core/src/main/java/com/fixguild/core/mapper/EquipmentMapper.java) | Mapper | 设备档案 Mapper | `EquipmentEntity`(继承/映射) | — |
| [TechnicianMapper.java](../../core/src/main/java/com/fixguild/core/mapper/TechnicianMapper.java) | Mapper | 技师档案 Mapper | `TechnicianEntity`(继承/映射) | — |
| [WorkOrderAttachmentMapper.java](../../core/src/main/java/com/fixguild/core/mapper/WorkOrderAttachmentMapper.java) | Mapper | 工单附件 Mapper | `WorkOrderAttachmentEntity`(继承/映射) | — |
| [WorkOrderCommandMapper.java](../../core/src/main/java/com/fixguild/core/mapper/WorkOrderCommandMapper.java) | Mapper | 工单请求幂等记录 Mapper | `WorkOrderCommandEntity`(继承/映射) | — |
| [WorkOrderDispatchMapper.java](../../core/src/main/java/com/fixguild/core/mapper/WorkOrderDispatchMapper.java) | Mapper | 派工记录 Mapper | `WorkOrderDispatchEntity`(继承/映射) | — |
| [WorkOrderLogMapper.java](../../core/src/main/java/com/fixguild/core/mapper/WorkOrderLogMapper.java) | Mapper | 工单日志 Mapper | `WorkOrderLogEntity`(继承/映射) | — |
| [WorkOrderMapper.java](../../core/src/main/java/com/fixguild/core/mapper/WorkOrderMapper.java) | Mapper | 工单 Mapper | `WorkOrderEntity`(继承/映射) | — |
| [WorkOrderSeqMapper.java](../../core/src/main/java/com/fixguild/core/mapper/WorkOrderSeqMapper.java) | Mapper | 工单号序列 Mapper | `WorkOrderSeqEntity`(继承/映射) | — |

### 模块：`common` — common（公共基础设施）（25 个文件）

#### 包 `com.fixguild.common.annotation`

> 通用注解：如 @IgnoreTenant（临时关闭多租户自动 SQL 过滤）

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [IgnoreTenant.java](../../common/src/main/java/com/fixguild/common/annotation/IgnoreTenant.java) | 拦截/AOP/配置 | 忽略 MyBatis-Flex 租户过滤 | — | `IgnoreTenantAspect`(AOP)、等共 3 项 |

#### 包 `com.fixguild.common.aspect`

> 通用 AOP 切面：拦截 @IgnoreTenant 并在执行前后安全切换与恢复租户忽略标记

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [IgnoreTenantAspect.java](../../common/src/main/java/com/fixguild/common/aspect/IgnoreTenantAspect.java) | 拦截/AOP/配置 | @IgnoreTenant 切面：方法执行期间关闭租户过滤，结束后恢复原状态（`@IgnoreTenant`） | `PlatformTenantServiceImpl`(AOP)、`TenantProvisionServiceImpl`(AOP)、`IgnoreTenant`(AOP)、`TenantContext` | — |

#### 包 `com.fixguild.common.auth`

> 鉴权上下文与常量：LoginContext 线程变量、LoginUser 快照、白名单与会话常量

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [AuthConstants.java](../../common/src/main/java/com/fixguild/common/auth/AuthConstants.java) | 枚举/基类/异常 | 登录与鉴权相关常量 | — | `SaTokenAuthInterceptor`(运行时)、等共 2 项 |
| [AuthWhitelist.java](../../common/src/main/java/com/fixguild/common/auth/AuthWhitelist.java) | 拦截/AOP/配置 | 鉴权白名单 | `DocRedirectController`(运行时)、`HealthController`(运行时)、`PlatformLoginController`(运行时)、`TechnicianLoginController`(运行时)、`TenantLoginController`(运行时) | `SaTokenAuthInterceptor` |
| [LoginContext.java](../../common/src/main/java/com/fixguild/common/auth/LoginContext.java) | 拦截/AOP/配置 | 当前请求登录用户上下文 | `LoginUser` | `CurrentUserController`、`StpInterfaceImpl`、`TenantProvisionServiceImpl`、`TenantRoleServiceImpl`、`TenantUserServiceImpl`、等共 7 项 |
| [LoginUser.java](../../common/src/main/java/com/fixguild/common/auth/LoginUser.java) | 枚举/基类/异常 | 当前请求的登录用户信息 | — | `SaTokenAuthInterceptor`(运行时)、等共 8 项 |

#### 包 `com.fixguild.common.config`

> 框架全局配置：Sa-Token 拦截链注册、MyBatis-Flex 方言/SQL 审计/监听器、OpenAPI 鉴权头

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [MyBatisFlexConfig.java](../../common/src/main/java/com/fixguild/common/config/MyBatisFlexConfig.java) | 拦截/AOP/配置 | MyBatis-Flex 全局配置 | `AuditFieldListener`、`MyTenantFactory`(运行时) | `WebApplication`(运行时) |
| [OpenApiConfig.java](../../common/src/main/java/com/fixguild/common/config/OpenApiConfig.java) | 拦截/AOP/配置 | OpenAPI 文档信息与鉴权请求头 | — | `WebApplication`(运行时) |
| [SaTokenConfig.java](../../common/src/main/java/com/fixguild/common/config/SaTokenConfig.java) | 拦截/AOP/配置 | Sa-Token 拦截器配置 | `SaTokenAuthInterceptor`、`StpInterfaceImpl`(运行时)、`PlatformTenantController`(AOP)、`TenantMenuController`(AOP)、`TenantRoleController`(AOP)、等共 6 项 | `WebApplication`(运行时) |

#### 包 `com.fixguild.common.domain`

> 公共模型基类：统一响应 CommonResponse、分页 PageParam/PageResult、实体基类 BaseEntity/TenantEntity

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [BaseEntity.java](../../common/src/main/java/com/fixguild/common/domain/BaseEntity.java) | 枚举/基类/异常 | 实体基类：所有业务表统一字段 | — | `SysMenuEntity`(继承/映射)、`SysTenantEntity`(继承/映射)、`TenantEntity`(继承/映射)、等共 4 项 |
| [CommonResponse.java](../../common/src/main/java/com/fixguild/common/domain/CommonResponse.java) | 枚举/基类/异常 | 统一 API 响应 | `ErrorCode`、`TraceIdFilter` | `GlobalExceptionHandler`(运行时)、等共 10 项 |
| [PageParam.java](../../common/src/main/java/com/fixguild/common/domain/PageParam.java) | 枚举/基类/异常 | 分页请求基类 | — | `PlatformTenantPageParam`(继承/映射)、`TenantRolePageParam`(继承/映射)、`TenantUserPageParam`(继承/映射) |
| [PageResult.java](../../common/src/main/java/com/fixguild/common/domain/PageResult.java) | 枚举/基类/异常 | 统一分页响应，避免直接暴露 MyBatis-Flex Page 的字段命名 | — | `PlatformTenantController`、`TenantRoleController`、`TenantUserController`、`PlatformTenantService`、`PlatformTenantServiceImpl`、等共 9 项 |
| [TenantEntity.java](../../common/src/main/java/com/fixguild/common/domain/TenantEntity.java) | 枚举/基类/异常 | 带租户字段的实体基类 | `BaseEntity`(继承/映射) | `SysRoleEntity`(继承/映射)、`SysUserEntity`(继承/映射)、`CustomerEntity`(继承/映射)、`EquipmentEntity`(继承/映射)、`TechnicianEntity`(继承/映射)、等共 7 项 |

#### 包 `com.fixguild.common.enums`

> 公共枚举：客户端标识 ClientCode、启停状态 EnableStatus、是否标记 YesNo、统一错误码 ErrorCode

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [ClientCode.java](../../common/src/main/java/com/fixguild/common/enums/ClientCode.java) | 枚举/基类/异常 | 登录端 | — | `CurrentUserController`、`TenantMenuController`、`LoginAttemptGuard`、`LoginRecordService`、`LoginRecordServiceImpl`、等共 12 项 |
| [EnableStatus.java](../../common/src/main/java/com/fixguild/common/enums/EnableStatus.java) | 枚举/基类/异常 | 通用启停状态 | — | `AuthServiceImpl`、`LoginServiceImpl`、`CurrentUserServiceImpl`、`PlatformTenantServiceImpl`、`TenantMenuServiceImpl`、等共 8 项 |
| [ErrorCode.java](../../common/src/main/java/com/fixguild/common/enums/ErrorCode.java) | 枚举/基类/异常 | 统一错误码 | — | `GlobalExceptionHandler`(运行时)、等共 14 项 |
| [YesNo.java](../../common/src/main/java/com/fixguild/common/enums/YesNo.java) | 枚举/基类/异常 | 通用是否标记 | — | `TenantProvisionServiceImpl`、`TenantRoleServiceImpl` |

#### 包 `com.fixguild.common.exception`

> 统一异常体系：BusinessException 业务异常与 GlobalExceptionHandler 全局异常转换器

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [BusinessException.java](../../common/src/main/java/com/fixguild/common/exception/BusinessException.java) | 枚举/基类/异常 | 业务异常 | `ErrorCode` | `GlobalExceptionHandler`(运行时)、等共 19 项 |
| [GlobalExceptionHandler.java](../../common/src/main/java/com/fixguild/common/exception/GlobalExceptionHandler.java) | 拦截/AOP/配置 | 全局异常处理 | `CommonResponse`(运行时)、`ErrorCode`(运行时)、`BusinessException`(运行时) | — |

#### 包 `com.fixguild.common.filter`

> Servlet 过滤器：TraceIdFilter 为全链路注入 MDC traceId 与 X-Trace-Id 响应头

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [TraceIdFilter.java](../../common/src/main/java/com/fixguild/common/filter/TraceIdFilter.java) | 拦截/AOP/配置 | 为每个请求生成 traceId，写入 MDC 和响应头 | `SaTokenAuthInterceptor`(运行时) | `WebApplication`(运行时)、等共 2 项 |

#### 包 `com.fixguild.common.interceptor`

> Spring MVC 拦截器：SaTokenAuthInterceptor 校验登录态、端匹配、写入租户/用户上下文并续期

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [SaTokenAuthInterceptor.java](../../common/src/main/java/com/fixguild/common/interceptor/SaTokenAuthInterceptor.java) | 拦截/AOP/配置 | Sa-Token 鉴权拦截器 | `AuthWhitelist`、`AuthConstants`(运行时)、`LoginUser`(运行时)、`CurrentUserController`(运行时)、`LoginContext`、等共 9 项 | `SaTokenConfig`、`TraceIdFilter`(运行时) |

#### 包 `com.fixguild.common.listener`

> MyBatis-Flex 实体监听器：AuditFieldListener 自动填充创建/更新人及时间戳与逻辑删除默认值

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [AuditFieldListener.java](../../common/src/main/java/com/fixguild/common/listener/AuditFieldListener.java) | 拦截/AOP/配置 | 审计字段填充：createBy/updateBy/createTime/updateTime/isDelete | `LoginContext`、等共 2 项 | `MyBatisFlexConfig` |

#### 包 `com.fixguild.common.tenant`

> 多租户基础设施：TenantContext 线程上下文与 MyTenantFactory 自动拼接 tenant_id 条件

| 文件 | 分层 | 职责说明 | 主要调用 / 依赖 | 被调用 / 引用 |
|---|---|---|---|---|
| [MyTenantFactory.java](../../common/src/main/java/com/fixguild/common/tenant/MyTenantFactory.java) | 拦截/AOP/配置 | MyBatis-Flex 多租户工厂 | `TenantContext`(运行时) | `MyBatisFlexConfig`(运行时) |
| [TenantContext.java](../../common/src/main/java/com/fixguild/common/tenant/TenantContext.java) | 拦截/AOP/配置 | 当前线程的租户上下文 | `ErrorCode`、`BusinessException` | `MyTenantFactory`(运行时)、`TenantRoleServiceImpl`、`TenantUserServiceImpl`、`IgnoreTenantAspect`、`SaTokenAuthInterceptor` |
