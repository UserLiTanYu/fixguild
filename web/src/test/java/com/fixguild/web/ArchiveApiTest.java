package com.fixguild.web;

import com.fixguild.account.security.LoginAttemptGuard;
import com.fixguild.common.enums.ClientCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * M3 批次 1：基础档案（客户/设备/技师）CRUD、账号绑定、工作量统计、租户隔离与权限测试。
 *
 * @author litanyu
 * @since 2026-12-07
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class ArchiveApiTest {

    /** 种子数据：T0001 客户一业务 ID。 */
    private static final String T1_CUSTOMER_1_UID = "00000000000000000000000000000501";

    /** 种子数据：T0001 客户二业务 ID。 */
    private static final String T1_CUSTOMER_2_UID = "00000000000000000000000000000502";

    /** 种子数据：T0002 客户一业务 ID。 */
    private static final String T2_CUSTOMER_1_UID = "00000000000000000000000000000503";

    /** 种子数据：T0001 技师一业务 ID。 */
    private static final String T1_TECH_1_UID = "00000000000000000000000000000401";

    /** 种子数据：T0001 技师二业务 ID。 */
    private static final String T1_TECH_2_UID = "00000000000000000000000000000402";

    /** 种子数据：T0001 租户管理员用户业务 ID。 */
    private static final String T1_TENANT_ADMIN_USER_UID = "00000000000000000000000000000102";

    /** 种子数据：T0001 技师一用户业务 ID。 */
    private static final String T1_TECH_1_USER_UID = "00000000000000000000000000000107";

    /** 种子数据：T0001 技师二用户业务 ID。 */
    private static final String T1_TECH_2_USER_UID = "00000000000000000000000000000109";

    /** 种子数据：T0002 技师一用户业务 ID。 */
    private static final String T2_TECH_1_USER_UID = "00000000000000000000000000000108";

    /** MockMvc 测试客户端。 */
    @Autowired
    private MockMvc mockMvc;

    /** JSON 序列化工具。 */
    @Autowired
    private ObjectMapper objectMapper;

    /** 登录失败锁定器，测试后清理避免互相干扰。 */
    @Autowired
    private LoginAttemptGuard loginAttemptGuard;

    /** 清理登录锁定状态。 */
    @AfterEach
    void clearLoginGuard() {
        loginAttemptGuard.clear(ClientCode.PLATFORM, "0", "admin");
        loginAttemptGuard.clear(ClientCode.TENANT, "T0001", "tenant_admin");
        loginAttemptGuard.clear(ClientCode.TENANT, "T0001", "tenant_user");
        loginAttemptGuard.clear(ClientCode.TENANT, "T0002", "tenant_admin");
        loginAttemptGuard.clear(ClientCode.TECHNICIAN, "T0001", "technician");
        loginAttemptGuard.clear(ClientCode.TECHNICIAN, "T0001", "technician2");
    }

    /** 客户 CRUD、同租户编码唯一、跨租户编码允许与跨租户查询 404 隔离。 */
    @Test
    void customerCrudAndIsolationShouldWork() throws Exception {
        String t1Token = loginTenant("T0001", "tenant_admin");
        String t2Token = loginTenant("T0002", "tenant_admin");

        // 1. 新增客户
        JsonNode createResp = postJson("/tenant/api/customer/create", t1Token, "tenant", """
                {
                  "customerCode": "CUS9001",
                  "name": "星辰科技园",
                  "contactName": "陈经理",
                  "address": "上海市浦东新区科苑路 88 号",
                  "longitude": 121.589123,
                  "latitude": 31.215678,
                  "customerLevel": 2,
                  "remark": "测试新增客户"
                }
                """);
        assertThat(createResp.path("code").asInt()).isZero();
        String customerUid = createResp.path("data").asString();
        assertThat(customerUid).hasSize(32);

        // 2. 同租户重复编码返回 409
        JsonNode dupResp = postJson("/tenant/api/customer/create", t1Token, "tenant", """
                {
                  "customerCode": "CUS9001",
                  "name": "重复编码客户"
                }
                """);
        assertThat(dupResp.path("code").asInt()).isEqualTo(409);

        // 3. 另一租户可使用相同编码
        JsonNode t2CreateResp = postJson("/tenant/api/customer/create", t2Token, "tenant", """
                {
                  "customerCode": "CUS9001",
                  "name": "第二租户星辰园"
                }
                """);
        assertThat(t2CreateResp.path("code").asInt()).isZero();

        // 4. 分页关键字筛选与详情验证（不暴露内部 id 或密文字段）
        JsonNode pageResp = postJson("/tenant/api/customer/page", t1Token, "tenant", """
                {
                  "pageNum": 1,
                  "pageSize": 10,
                  "keyword": "CUS9001"
                }
                """);
        assertThat(pageResp.path("code").asInt()).isZero();
        assertThat(pageResp.path("data").path("total").asLong()).isEqualTo(1L);
        assertThat(pageResp.path("data").path("records").get(0).path("uid").asString()).isEqualTo(customerUid);

        JsonNode updateResp = postJson("/tenant/api/customer/update", t1Token, "tenant", """
                {
                  "uid": "%s",
                  "name": "星辰科技园-更新",
                  "customerLevel": 3
                }
                """.formatted(customerUid));
        assertThat(updateResp.path("code").asInt()).isZero();

        JsonNode detailResp = postJson("/tenant/api/customer/detail", t1Token, "tenant", """
                {
                  "uid": "%s"
                }
                """.formatted(customerUid));
        assertThat(detailResp.path("code").asInt()).isZero();
        assertThat(detailResp.path("data").path("name").asString()).isEqualTo("星辰科技园-更新");
        assertThat(detailResp.path("data").path("customerLevel").asInt()).isEqualTo(3);
        assertThat(detailResp.path("data").has("id")).isFalse();
        assertThat(detailResp.path("data").has("contactMobileCipher")).isFalse();

        // 5. 租户隔离：T0002 按 uid 查/改 T0001 客户返回 404
        JsonNode crossDetail = postJson("/tenant/api/customer/detail", t2Token, "tenant", """
                {
                  "uid": "%s"
                }
                """.formatted(customerUid));
        assertThat(crossDetail.path("code").asInt()).isEqualTo(404);

        JsonNode crossUpdate = postJson("/tenant/api/customer/update", t2Token, "tenant", """
                {
                  "uid": "%s",
                  "name": "越权修改"
                }
                """.formatted(customerUid));
        assertThat(crossUpdate.path("code").asInt()).isEqualTo(404);
    }

    /** 设备 CRUD、客户归属校验、日期/状态校验与跨租户隔离。 */
    @Test
    void equipmentCrudAndCustomerValidationShouldWork() throws Exception {
        String t1Token = loginTenant("T0001", "tenant_admin");
        String t2Token = loginTenant("T0002", "tenant_admin");

        // 1. 按本租户客户筛选与跨租户客户筛选
        JsonNode t1CustomerEquip = postJson("/tenant/api/equipment/page", t1Token, "tenant", """
                {
                  "pageNum": 1,
                  "pageSize": 20,
                  "customerUid": "%s"
                }
                """.formatted(T1_CUSTOMER_1_UID));
        assertThat(t1CustomerEquip.path("code").asInt()).isZero();
        assertThat(t1CustomerEquip.path("data").path("total").asLong()).isGreaterThanOrEqualTo(2L);

        JsonNode crossCustomerEquip = postJson("/tenant/api/equipment/page", t1Token, "tenant", """
                {
                  "pageNum": 1,
                  "pageSize": 20,
                  "customerUid": "%s"
                }
                """.formatted(T2_CUSTOMER_1_UID));
        assertThat(crossCustomerEquip.path("code").asInt()).isZero();
        assertThat(crossCustomerEquip.path("data").path("total").asLong()).isZero();

        // 2. 新增设备绑定跨租户客户应返回 404
        JsonNode crossBind = postJson("/tenant/api/equipment/create", t1Token, "tenant", """
                {
                  "customerUid": "%s",
                  "equipmentCode": "EQ9000",
                  "equipmentName": "越权设备"
                }
                """.formatted(T2_CUSTOMER_1_UID));
        assertThat(crossBind.path("code").asInt()).isEqualTo(404);

        // 3. 保修截止日期早于安装日期返回 400
        JsonNode badDate = postJson("/tenant/api/equipment/create", t1Token, "tenant", """
                {
                  "customerUid": "%s",
                  "equipmentCode": "EQ9000",
                  "equipmentName": "日期非法设备",
                  "installDate": "2026-06-01",
                  "warrantyEndDate": "2026-05-01"
                }
                """.formatted(T1_CUSTOMER_1_UID));
        assertThat(badDate.path("code").asInt()).isEqualTo(400);

        // 4. 正常新增设备
        JsonNode createResp = postJson("/tenant/api/equipment/create", t1Token, "tenant", """
                {
                  "customerUid": "%s",
                  "equipmentCode": "EQ9001",
                  "equipmentName": "变频冷水机组",
                  "model": "CH-500",
                  "brand": "开利",
                  "installDate": "2025-01-15",
                  "warrantyEndDate": "2028-01-15",
                  "location": "B1 制冷机房"
                }
                """.formatted(T1_CUSTOMER_1_UID));
        assertThat(createResp.path("code").asInt()).isZero();
        String equipmentUid = createResp.path("data").asString();

        // 5. 同租户设备编码重复返回 409
        JsonNode dupCode = postJson("/tenant/api/equipment/create", t1Token, "tenant", """
                {
                  "customerUid": "%s",
                  "equipmentCode": "EQ9001",
                  "equipmentName": "重复设备"
                }
                """.formatted(T1_CUSTOMER_1_UID));
        assertThat(dupCode.path("code").asInt()).isEqualTo(409);

        // 6. 编辑切换所属客户与状态，再查详情确认
        JsonNode updateResp = postJson("/tenant/api/equipment/update", t1Token, "tenant", """
                {
                  "uid": "%s",
                  "customerUid": "%s",
                  "status": 2,
                  "location": "B2 制冷机房"
                }
                """.formatted(equipmentUid, T1_CUSTOMER_2_UID));
        assertThat(updateResp.path("code").asInt()).isZero();

        JsonNode detailResp = postJson("/tenant/api/equipment/detail", t1Token, "tenant", """
                {
                  "uid": "%s"
                }
                """.formatted(equipmentUid));
        assertThat(detailResp.path("code").asInt()).isZero();
        assertThat(detailResp.path("data").path("customerUid").asString()).isEqualTo(T1_CUSTOMER_2_UID);
        assertThat(detailResp.path("data").path("customerName").asString()).isEqualTo("演示客户二");
        assertThat(detailResp.path("data").path("status").asInt()).isEqualTo(2);
        assertThat(detailResp.path("data").path("location").asString()).isEqualTo("B2 制冷机房");

        // 7. 租户隔离：T0002 查询 T0001 设备返回 404
        JsonNode crossDetail = postJson("/tenant/api/equipment/detail", t2Token, "tenant", """
                {
                  "uid": "%s"
                }
                """.formatted(equipmentUid));
        assertThat(crossDetail.path("code").asInt()).isEqualTo(404);
    }

    /** 技师 CRUD、账号绑定校验、登录态定位、工作量统计与跨租户隔离。 */
    @Test
    void technicianCrudBindingWorkloadAndLoginIdentityShouldWork() throws Exception {
        // 1. 校验三端登录返回 dataScope 与技师端 technicianUid
        JsonNode platformLogin = postLogin("/account/api/platform/login", """
                {
                  "username": "admin",
                  "password": "admin123"
                }
                """);
        assertThat(platformLogin.path("data").path("userInfo").path("dataScope").asInt()).isEqualTo(1);
        assertThat(platformLogin.path("data").path("userInfo").path("technicianUid").isNull()).isTrue();

        JsonNode tenantLogin = postLogin("/account/api/tenant/login", """
                {
                  "tenantCode": "T0001",
                  "username": "tenant_admin",
                  "password": "admin123"
                }
                """);
        assertThat(tenantLogin.path("data").path("userInfo").path("dataScope").asInt()).isEqualTo(2);
        assertThat(tenantLogin.path("data").path("userInfo").path("technicianUid").isNull()).isTrue();
        String t1Token = tenantLogin.path("data").path("tokenValue").asString();

        JsonNode techLogin = postLogin("/account/api/technician/login", """
                {
                  "tenantCode": "T0001",
                  "username": "technician",
                  "password": "admin123"
                }
                """);
        assertThat(techLogin.path("data").path("userInfo").path("dataScope").asInt()).isEqualTo(3);
        assertThat(techLogin.path("data").path("userInfo").path("technicianUid").asString())
                .isEqualTo(T1_TECH_1_UID);
        String techToken = techLogin.path("data").path("tokenValue").asString();

        JsonNode techInfo = postJson("/account/api/technician/user/info", techToken, "technician", null);
        assertThat(techInfo.path("data").path("dataScope").asInt()).isEqualTo(3);
        assertThat(techInfo.path("data").path("technicianUid").asString()).isEqualTo(T1_TECH_1_UID);

        // 2. 分页应反查出绑定账号信息且不泄露密文/主键
        JsonNode pageResp = postJson("/tenant/api/technician/page", t1Token, "tenant", """
                {
                  "pageNum": 1,
                  "pageSize": 20,
                  "keyword": "TECH0001"
                }
                """);
        assertThat(pageResp.path("code").asInt()).isZero();
        assertThat(pageResp.path("data").path("total").asLong()).isEqualTo(1L);
        JsonNode firstTech = pageResp.path("data").path("records").get(0);
        assertThat(firstTech.path("userUid").asString()).isEqualTo(T1_TECH_1_USER_UID);
        assertThat(firstTech.path("username").asString()).isEqualTo("technician");
        assertThat(firstTech.has("id")).isFalse();
        assertThat(firstTech.has("mobileCipher")).isFalse();

        // 3. 账号绑定边界校验：非技师端 400、跨租户账号 404、已被绑定账号 409
        JsonNode nonTechAccount = postJson("/tenant/api/technician/create", t1Token, "tenant", """
                {
                  "technicianCode": "TECH9000",
                  "name": "错端绑定",
                  "userUid": "%s"
                }
                """.formatted(T1_TENANT_ADMIN_USER_UID));
        assertThat(nonTechAccount.path("code").asInt()).isEqualTo(400);

        JsonNode crossTenantAccount = postJson("/tenant/api/technician/create", t1Token, "tenant", """
                {
                  "technicianCode": "TECH9000",
                  "name": "跨租户绑定",
                  "userUid": "%s"
                }
                """.formatted(T2_TECH_1_USER_UID));
        assertThat(crossTenantAccount.path("code").asInt()).isEqualTo(404);

        JsonNode duplicateAccount = postJson("/tenant/api/technician/create", t1Token, "tenant", """
                {
                  "technicianCode": "TECH9000",
                  "name": "重复绑定",
                  "userUid": "%s"
                }
                """.formatted(T1_TECH_1_USER_UID));
        assertThat(duplicateAccount.path("code").asInt()).isEqualTo(409);

        // 4. 新增未绑定账号技师、修改状态与工作量查询
        JsonNode createResp = postJson("/tenant/api/technician/create", t1Token, "tenant", """
                {
                  "technicianCode": "TECH9001",
                  "name": "王师傅",
                  "skillTags": "暖通,制冷",
                  "level": 2,
                  "maxOrderCount": 6,
                  "entryTime": "2025-05-01"
                }
                """);
        assertThat(createResp.path("code").asInt()).isZero();
        String newTechUid = createResp.path("data").asString();

        JsonNode badStatus = postJson("/tenant/api/technician/status", t1Token, "tenant", """
                {
                  "uid": "%s",
                  "status": 9
                }
                """.formatted(newTechUid));
        assertThat(badStatus.path("code").asInt()).isEqualTo(400);

        JsonNode statusResp = postJson("/tenant/api/technician/status", t1Token, "tenant", """
                {
                  "uid": "%s",
                  "status": 3
                }
                """.formatted(newTechUid));
        assertThat(statusResp.path("code").asInt()).isZero();

        // 5. 解绑种子技师二账号 -> 改绑到新建技师 -> 登录后定位新技师 -> 还原种子数据
        try {
            JsonNode unbindResp = postJson("/tenant/api/technician/update", t1Token, "tenant", """
                    {
                      "uid": "%s",
                      "unbindUser": true
                    }
                    """.formatted(T1_TECH_2_UID));
            assertThat(unbindResp.path("code").asInt()).isZero();

            JsonNode rebindResp = postJson("/tenant/api/technician/update", t1Token, "tenant", """
                    {
                      "uid": "%s",
                      "userUid": "%s",
                      "skillTags": "暖通,制冷,弱电"
                    }
                    """.formatted(newTechUid, T1_TECH_2_USER_UID));
            assertThat(rebindResp.path("code").asInt()).isZero();

            JsonNode tech2Login = postLogin("/account/api/technician/login", """
                    {
                      "tenantCode": "T0001",
                      "username": "technician2",
                      "password": "admin123"
                    }
                    """);
            assertThat(tech2Login.path("data").path("userInfo").path("technicianUid").asString())
                    .isEqualTo(newTechUid);
        } finally {
            postJson("/tenant/api/technician/update", t1Token, "tenant", """
                    {
                      "uid": "%s",
                      "unbindUser": true
                    }
                    """.formatted(newTechUid));
            postJson("/tenant/api/technician/update", t1Token, "tenant", """
                    {
                      "uid": "%s",
                      "userUid": "%s"
                    }
                    """.formatted(T1_TECH_2_UID, T1_TECH_2_USER_UID));
        }

        // 6. 工作量统计只包含当前租户数据
        JsonNode workloadResp = postJson("/tenant/api/technician/workload", t1Token, "tenant", "{}");
        assertThat(workloadResp.path("code").asInt()).isZero();
        JsonNode workloadList = workloadResp.path("data");
        assertThat(workloadList.size()).isGreaterThanOrEqualTo(3);
        boolean foundNewTech = false;
        for (int i = 0; i < workloadList.size(); i++) {
            JsonNode item = workloadList.get(i);
            if (newTechUid.equals(item.path("uid").asString())) {
                foundNewTech = true;
                assertThat(item.path("status").asInt()).isEqualTo(3);
                assertThat(item.path("maxOrderCount").asInt()).isEqualTo(6);
                assertThat(item.path("availableSlots").asInt()).isEqualTo(6);
                assertThat(item.path("assignedCount").asInt()).isZero();
            }
        }
        assertThat(foundNewTech).isTrue();

        // 7. 租户隔离：T0002 修改 T0001 技师返回 404
        String t2Token = loginTenant("T0002", "tenant_admin");
        JsonNode crossStatus = postJson("/tenant/api/technician/status", t2Token, "tenant", """
                {
                  "uid": "%s",
                  "status": 4
                }
                """.formatted(newTechUid));
        assertThat(crossStatus.path("code").asInt()).isEqualTo(404);
    }

    /** 缺少档案权限的租户普通用户调用客户/设备/技师接口应返回 403。 */
    @Test
    void userWithoutArchivePermissionsShouldReturn403() throws Exception {
        String userToken = loginTenant("T0001", "tenant_user");

        assertThat(postJson("/tenant/api/customer/page", userToken, "tenant", "{}").path("code").asInt())
                .isEqualTo(403);
        assertThat(postJson("/tenant/api/customer/create", userToken, "tenant", """
                {"customerCode": "C403", "name": "无权限"}
                """).path("code").asInt()).isEqualTo(403);
        assertThat(postJson("/tenant/api/equipment/page", userToken, "tenant", "{}").path("code").asInt())
                .isEqualTo(403);
        assertThat(postJson("/tenant/api/equipment/detail", userToken, "tenant", """
                {"uid": "00000000000000000000000000000601"}
                """).path("code").asInt()).isEqualTo(403);
        assertThat(postJson("/tenant/api/technician/page", userToken, "tenant", "{}").path("code").asInt())
                .isEqualTo(403);
        assertThat(postJson("/tenant/api/technician/workload", userToken, "tenant", "{}").path("code").asInt())
                .isEqualTo(403);
    }

    /** 租户端登录并返回 token。 */
    private String loginTenant(String tenantCode, String username) throws Exception {
        JsonNode login = postLogin("/account/api/tenant/login", """
                {
                  "tenantCode": "%s",
                  "username": "%s",
                  "password": "admin123"
                }
                """.formatted(tenantCode, username));
        assertThat(login.path("code").asInt()).isZero();
        return login.path("data").path("tokenValue").asString();
    }

    /** 发送登录请求。 */
    private JsonNode postLogin(String path, String body) throws Exception {
        MvcResult result = mockMvc.perform(post(path)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    /** 携带登录态发送 POST 请求。 */
    private JsonNode postJson(String path, String token, String clientCode, String body) throws Exception {
        MockHttpServletRequestBuilder request = post(path)
                .header("satoken", token)
                .header("client-code", clientCode)
                .contentType(MediaType.APPLICATION_JSON);
        if (body != null) {
            request.content(body);
        }
        MvcResult result = mockMvc.perform(request)
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}
