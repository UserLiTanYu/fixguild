package com.fixguild.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * M3 基础档案种子与权限菜单测试。
 *
 * <p>校验每租户技师、客户、设备种子数据，以及租户端/技师端工单权限是否已绑定。</p>
 *
 * @author litanyu
 * @since 2026-11-30
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class M3SeedDataTest {

    /** MockMvc 测试客户端。 */
    @Autowired
    private MockMvc mockMvc;

    /** JSON 序列化工具。 */
    @Autowired
    private ObjectMapper objectMapper;

    /** JDBC 查询工具。 */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** 每个租户应有两名技师，且都绑定技师端账号。 */
    @Test
    void technicianSeedShouldBindTwoAccountsPerTenant() {
        assertThat(count("SELECT COUNT(*) FROM technician")).isEqualTo(4);
        assertThat(count("SELECT COUNT(*) FROM technician WHERE tenant_id = 'T0001'")).isEqualTo(2);
        assertThat(count("SELECT COUNT(*) FROM technician WHERE tenant_id = 'T0002'")).isEqualTo(2);
        assertThat(count("""
                SELECT COUNT(*)
                FROM technician t
                JOIN sys_user u ON u.id = t.user_id
                WHERE u.tenant_id = t.tenant_id
                  AND u.client_code = 'technician'
                  AND u.is_delete = 0
                """)).isEqualTo(4);
    }

    /** 每租户应有两个客户、三台设备，设备必须归属同租户客户。 */
    @Test
    void customerAndEquipmentSeedShouldBeTenantConsistent() {
        assertThat(count("SELECT COUNT(*) FROM customer")).isEqualTo(4);
        assertThat(count("SELECT COUNT(*) FROM customer WHERE tenant_id = 'T0001'")).isEqualTo(2);
        assertThat(count("SELECT COUNT(*) FROM customer WHERE tenant_id = 'T0002'")).isEqualTo(2);
        assertThat(count("SELECT COUNT(*) FROM equipment")).isEqualTo(6);
        assertThat(count("SELECT COUNT(*) FROM equipment WHERE tenant_id = 'T0001'")).isEqualTo(3);
        assertThat(count("SELECT COUNT(*) FROM equipment WHERE tenant_id = 'T0002'")).isEqualTo(3);
        assertThat(count("""
                SELECT COUNT(*)
                FROM equipment e
                JOIN customer c ON c.id = e.customer_id
                WHERE c.tenant_id = e.tenant_id
                  AND c.is_delete = 0
                  AND e.is_delete = 0
                """)).isEqualTo(6);
    }

    /** 租户管理员应拥有 M3 工单、客户、设备、技师权限。 */
    @Test
    void tenantAdminShouldHaveM3Permissions() throws Exception {
        String token = login("/account/api/tenant/login", """
                {
                  "tenantCode": "T0001",
                  "username": "tenant_admin",
                  "password": "admin123"
                }
                """);
        JsonNode auth = postJson("/account/api/tenant/user/auth", token, "tenant");
        assertThat(auth.path("code").asInt()).isZero();
        assertThat(texts(auth.path("data").path("permissions")))
                .contains("tenant:work-order:page",
                        "tenant:work-order:detail",
                        "tenant:work-order:create",
                        "tenant:work-order:update",
                        "tenant:work-order:assign",
                        "tenant:work-order:cancel",
                        "tenant:work-order:confirm",
                        "tenant:work-order:reopen",
                        "tenant:customer:page",
                        "tenant:customer:create",
                        "tenant:customer:update",
                        "tenant:customer:detail",
                        "tenant:equipment:page",
                        "tenant:equipment:create",
                        "tenant:equipment:update",
                        "tenant:equipment:detail",
                        "tenant:technician:page",
                        "tenant:technician:create",
                        "tenant:technician:update",
                        "tenant:technician:status",
                        "tenant:technician:workload");
    }

    /** 技师应拥有完整的技师端工单权限。 */
    @Test
    void technicianShouldHaveAllWorkOrderPermissions() throws Exception {
        String token = login("/account/api/technician/login", """
                {
                  "tenantCode": "T0001",
                  "username": "technician",
                  "password": "admin123"
                }
                """);
        JsonNode auth = postJson("/account/api/technician/user/auth", token, "technician");
        assertThat(auth.path("code").asInt()).isZero();
        assertThat(texts(auth.path("data").path("permissions")))
                .contains("technician:work-order:page",
                        "technician:work-order:detail",
                        "technician:work-order:accept",
                        "technician:work-order:reject",
                        "technician:work-order:start",
                        "technician:work-order:complete",
                        "technician:work-order:today");
    }

    /** 平台管理员应拥有全局工单查询权限。 */
    @Test
    void platformAdminShouldHaveGlobalWorkOrderPermissions() throws Exception {
        String token = login("/account/api/platform/login", """
                {
                  "username": "admin",
                  "password": "admin123"
                }
                """);
        JsonNode auth = postJson("/account/api/platform/user/auth", token, "platform");
        assertThat(auth.path("code").asInt()).isZero();
        assertThat(texts(auth.path("data").path("permissions")))
                .contains("platform:work-order:page",
                        "platform:work-order:detail");
    }

    /**
     * 查询单值计数。
     *
     * @param sql SQL
     * @return 计数
     */
    private int count(String sql) {
        Integer value = jdbcTemplate.queryForObject(sql, Integer.class);
        return value == null ? 0 : value;
    }

    /**
     * 登录并返回 token。
     *
     * @param path 登录路径
     * @param body 请求体
     * @return token
     * @throws Exception 请求失败
     */
    private String login(String path, String body) throws Exception {
        MvcResult result = mockMvc.perform(post(path)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(response.path("code").asInt()).isZero();
        return response.path("data").path("tokenValue").asString();
    }

    /**
     * 带登录态 POST。
     *
     * @param path       路径
     * @param token      登录 token
     * @param clientCode 登录端
     * @return 响应 JSON
     * @throws Exception 请求失败
     */
    private JsonNode postJson(String path, String token, String clientCode) throws Exception {
        MvcResult result = mockMvc.perform(post(path)
                        .header("satoken", token)
                        .header("client-code", clientCode)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    /**
     * 提取字符串数组。
     *
     * @param array JSON 数组
     * @return 字符串列表
     */
    private List<String> texts(JsonNode array) {
        List<String> values = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            values.add(array.get(i).asString());
        }
        return values;
    }
}
