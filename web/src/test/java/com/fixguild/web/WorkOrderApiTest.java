package com.fixguild.web;

import com.fixguild.account.security.LoginAttemptGuard;
import com.fixguild.common.enums.ClientCode;
import com.fixguild.core.support.WorkOrderNoGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * M3 工单核心接口集成测试（批次 2 起逐步补齐）。
 *
 * <p>每次测试结束后清理工单 6 张表，保证不污染共享 H2 种子状态及其他测试类。</p>
 *
 * @author litanyu
 * @since 2026-12-10
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class WorkOrderApiTest {

    /** 种子数据：T0001 客户一业务 ID。 */
    private static final String T1_CUSTOMER_1_UID = "00000000000000000000000000000501";

    /** 种子数据：T0001 客户二业务 ID。 */
    private static final String T1_CUSTOMER_2_UID = "00000000000000000000000000000502";

    /** 种子数据：T0002 客户一业务 ID。 */
    private static final String T2_CUSTOMER_1_UID = "00000000000000000000000000000503";

    /** 种子数据：T0001 客户一设备一（中央空调）。 */
    private static final String T1_C1_EQUIPMENT_1_UID = "00000000000000000000000000000601";

    /** 种子数据：T0001 客户二设备三（消防水泵）。 */
    private static final String T1_C2_EQUIPMENT_3_UID = "00000000000000000000000000000603";

    /** MockMvc 测试客户端。 */
    @Autowired
    private MockMvc mockMvc;

    /** JSON 序列化工具。 */
    @Autowired
    private ObjectMapper objectMapper;

    /** 登录失败锁定器。 */
    @Autowired
    private LoginAttemptGuard loginAttemptGuard;

    /** JDBC 工具，用于测试后清理工单表与校验底层状态。 */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** 工单号生成器。 */
    @Autowired
    private WorkOrderNoGenerator workOrderNoGenerator;

    /** 清理工单测试数据与登录锁定状态。 */
    @AfterEach
    void cleanUp() {
        jdbcTemplate.execute("DELETE FROM work_order_command");
        jdbcTemplate.execute("DELETE FROM work_order_dispatch");
        jdbcTemplate.execute("DELETE FROM work_order_attachment");
        jdbcTemplate.execute("DELETE FROM work_order_log");
        jdbcTemplate.execute("DELETE FROM work_order");
        jdbcTemplate.execute("DELETE FROM work_order_seq");
        jdbcTemplate.execute("UPDATE technician SET current_order_count = 0");

        loginAttemptGuard.clear(ClientCode.PLATFORM, "0", "admin");
        loginAttemptGuard.clear(ClientCode.TENANT, "T0001", "tenant_admin");
        loginAttemptGuard.clear(ClientCode.TENANT, "T0001", "tenant_user");
        loginAttemptGuard.clear(ClientCode.TENANT, "T0002", "tenant_admin");
        loginAttemptGuard.clear(ClientCode.TECHNICIAN, "T0001", "technician");
        loginAttemptGuard.clear(ClientCode.TECHNICIAN, "T0001", "technician2");
    }

    /** 创建、详情、分页筛选、编辑乐观锁与租户隔离。 */
    @Test
    void tenantWorkOrderCrudAndIsolationShouldWork() throws Exception {
        String t1Token = loginTenant("T0001", "tenant_admin");
        String t2Token = loginTenant("T0002", "tenant_admin");

        // 1. 缺少 X-Request-Id 应返回 400
        JsonNode missingReqId = postJson("/tenant/api/work-order/create", t1Token, "tenant", null, """
                {
                  "customerUid": "%s",
                  "title": "缺少幂等 ID"
                }
                """.formatted(T1_CUSTOMER_1_UID));
        assertThat(missingReqId.path("code").asInt()).isEqualTo(400);

        // 2. 请求头与请求体 requestId 不一致返回 400
        JsonNode mismatchReqId = postJson("/tenant/api/work-order/create", t1Token, "tenant", "REQ-H1", """
                {
                  "customerUid": "%s",
                  "title": "幂等 ID 不一致",
                  "requestId": "REQ-B2"
                }
                """.formatted(T1_CUSTOMER_1_UID));
        assertThat(mismatchReqId.path("code").asInt()).isEqualTo(400);

        // 3. 所选设备不属于目标客户返回 400
        JsonNode wrongEquipment = postJson("/tenant/api/work-order/create", t1Token, "tenant", "REQ-WRONG-EQ", """
                {
                  "customerUid": "%s",
                  "equipmentUid": "%s",
                  "title": "设备客户不匹配"
                }
                """.formatted(T1_CUSTOMER_1_UID, T1_C2_EQUIPMENT_3_UID));
        assertThat(wrongEquipment.path("code").asInt()).isEqualTo(400);

        // 4. 正常创建工单（含附件元数据）
        String todayPrefix = "WO" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        JsonNode createResp = postJson("/tenant/api/work-order/create", t1Token, "tenant", "REQ-CREATE-001", """
                {
                  "customerUid": "%s",
                  "equipmentUid": "%s",
                  "title": "三楼会议室空调不制冷",
                  "description": "出风口异响且温度不降",
                  "priority": 3,
                  "expectTime": "2026-12-20 10:00:00",
                  "attachments": [
                    {
                      "fileName": "before.jpg",
                      "fileKey": "workorder/2026/12/10/before.jpg",
                      "fileType": 1,
                      "fileSize": 20480
                    }
                  ],
                  "remark": "请尽快处理"
                }
                """.formatted(T1_CUSTOMER_1_UID, T1_C1_EQUIPMENT_1_UID));
        assertThat(createResp.path("code").asInt()).isZero();
        String orderUid = createResp.path("data").path("orderUid").asString();
        String orderNo = createResp.path("data").path("orderNo").asString();
        assertThat(orderUid).hasSize(32);
        assertThat(orderNo).startsWith(todayPrefix).hasSize(16);

        // 5. 详情查询：返回客户、设备、日志（带 traceId）、附件，且不暴露内部 id
        JsonNode detailResp = postJson("/tenant/api/work-order/detail", t1Token, "tenant", null, """
                {
                  "orderUid": "%s"
                }
                """.formatted(orderUid));
        assertThat(detailResp.path("code").asInt()).isZero();
        JsonNode detail = detailResp.path("data");
        assertThat(detail.path("orderUid").asString()).isEqualTo(orderUid);
        assertThat(detail.path("orderNo").asString()).isEqualTo(orderNo);
        assertThat(detail.path("status").asString()).isEqualTo("PENDING");
        assertThat(detail.path("version").asInt()).isZero();
        assertThat(detail.has("id")).isFalse();
        assertThat(detail.path("customer").path("uid").asString()).isEqualTo(T1_CUSTOMER_1_UID);
        assertThat(detail.path("equipment").path("uid").asString()).isEqualTo(T1_C1_EQUIPMENT_1_UID);
        assertThat(detail.path("attachments")).hasSize(1);
        assertThat(detail.path("attachments").get(0).path("fileName").asString()).isEqualTo("before.jpg");
        assertThat(detail.path("logs")).hasSize(1);
        assertThat(detail.path("logs").get(0).path("action").asString()).isEqualTo("CREATE");
        assertThat(detail.path("logs").get(0).path("toStatus").asString()).isEqualTo("PENDING");
        assertThat(detail.path("logs").get(0).path("traceId").asString()).isNotBlank();

        // 6. 分页查询：按关键字、状态、优先级、客户筛选
        JsonNode pageResp = postJson("/tenant/api/work-order/page", t1Token, "tenant", null, """
                {
                  "pageNum": 1,
                  "pageSize": 10,
                  "status": "PENDING",
                  "priority": 3,
                  "customerUid": "%s",
                  "keyword": "空调"
                }
                """.formatted(T1_CUSTOMER_1_UID));
        assertThat(pageResp.path("code").asInt()).isZero();
        assertThat(pageResp.path("data").path("total").asLong()).isEqualTo(1L);
        assertThat(pageResp.path("data").path("records").get(0).path("orderUid").asString()).isEqualTo(orderUid);
        assertThat(pageResp.path("data").path("records").get(0).has("id")).isFalse();

        // 按跨租户客户筛选应返回空页
        JsonNode crossCustomerPage = postJson("/tenant/api/work-order/page", t1Token, "tenant", null, """
                {
                  "pageNum": 1,
                  "pageSize": 10,
                  "customerUid": "%s"
                }
                """.formatted(T2_CUSTOMER_1_UID));
        assertThat(crossCustomerPage.path("code").asInt()).isZero();
        assertThat(crossCustomerPage.path("data").path("total").asLong()).isZero();

        // 7. PENDING 状态编辑成功且乐观锁版本 +1
        JsonNode updateResp = postJson("/tenant/api/work-order/update", t1Token, "tenant", null, """
                {
                  "orderUid": "%s",
                  "title": "三楼会议室空调不制冷（紧急）",
                  "priority": 4,
                  "expectTime": "2026-12-20 09:00:00"
                }
                """.formatted(orderUid));
        assertThat(updateResp.path("code").asInt()).isZero();

        JsonNode afterUpdate = postJson("/tenant/api/work-order/detail", t1Token, "tenant", null, """
                {
                  "orderUid": "%s"
                }
                """.formatted(orderUid));
        assertThat(afterUpdate.path("data").path("title").asString()).isEqualTo("三楼会议室空调不制冷（紧急）");
        assertThat(afterUpdate.path("data").path("priority").asInt()).isEqualTo(4);
        assertThat(afterUpdate.path("data").path("version").asInt()).isEqualTo(1);

        // 8. 租户隔离：T0002 按 orderUid 查/改 T0001 工单返回 404，分页不可见
        JsonNode crossDetail = postJson("/tenant/api/work-order/detail", t2Token, "tenant", null, """
                {
                  "orderUid": "%s"
                }
                """.formatted(orderUid));
        assertThat(crossDetail.path("code").asInt()).isEqualTo(404);

        JsonNode crossUpdate = postJson("/tenant/api/work-order/update", t2Token, "tenant", null, """
                {
                  "orderUid": "%s",
                  "title": "越权修改"
                }
                """.formatted(orderUid));
        assertThat(crossUpdate.path("code").asInt()).isEqualTo(404);

        JsonNode t2Page = postJson("/tenant/api/work-order/page", t2Token, "tenant", null, "{}");
        assertThat(t2Page.path("code").asInt()).isZero();
        assertThat(t2Page.path("data").path("total").asLong()).isZero();
    }

    /** 幂等重放与失败后同 requestId 重试验证。 */
    @Test
    void createIdempotencyReplayAndFailedRetryShouldWork() throws Exception {
        String t1Token = loginTenant("T0001", "tenant_admin");

        // 1. 首次创建成功，相同 requestId 重复提交应返回同一工单且不重复落库
        JsonNode first = postJson("/tenant/api/work-order/create", t1Token, "tenant", "REQ-IDEMP-001", """
                {
                  "customerUid": "%s",
                  "title": "幂等测试工单"
                }
                """.formatted(T1_CUSTOMER_1_UID));
        assertThat(first.path("code").asInt()).isZero();

        JsonNode replay = postJson("/tenant/api/work-order/create", t1Token, "tenant", "REQ-IDEMP-001", """
                {
                  "customerUid": "%s",
                  "title": "幂等测试工单"
                }
                """.formatted(T1_CUSTOMER_1_UID));
        assertThat(replay.path("code").asInt()).isZero();
        assertThat(replay.path("data").path("orderUid").asString())
                .isEqualTo(first.path("data").path("orderUid").asString());
        assertThat(replay.path("data").path("orderNo").asString())
                .isEqualTo(first.path("data").path("orderNo").asString());

        Integer orderCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM work_order WHERE tenant_id = 'T0001'", Integer.class);
        assertThat(orderCount).isEqualTo(1);

        // 2. 首次请求因跨租户客户失败（404），幂等记录落 FAILED；修正参数后复用同一 requestId 重试应成功
        JsonNode failedAttempt = postJson("/tenant/api/work-order/create", t1Token, "tenant", "REQ-RETRY-001", """
                {
                  "customerUid": "%s",
                  "title": "失败重试工单"
                }
                """.formatted(T2_CUSTOMER_1_UID));
        assertThat(failedAttempt.path("code").asInt()).isEqualTo(404);

        Integer cmdStatusAfterFail = jdbcTemplate.queryForObject(
                "SELECT status FROM work_order_command WHERE tenant_id = 'T0001' AND request_id = 'REQ-RETRY-001'",
                Integer.class);
        assertThat(cmdStatusAfterFail).isEqualTo(2);

        JsonNode retrySuccess = postJson("/tenant/api/work-order/create", t1Token, "tenant", "REQ-RETRY-001", """
                {
                  "customerUid": "%s",
                  "title": "失败重试工单"
                }
                """.formatted(T1_CUSTOMER_2_UID));
        assertThat(retrySuccess.path("code").asInt()).isZero();
        assertThat(retrySuccess.path("data").path("orderUid").asString()).hasSize(32);

        Integer cmdStatusAfterRetry = jdbcTemplate.queryForObject(
                "SELECT status FROM work_order_command WHERE tenant_id = 'T0001' AND request_id = 'REQ-RETRY-001'",
                Integer.class);
        assertThat(cmdStatusAfterRetry).isEqualTo(1);
    }

    /** 缺少工单权限的租户普通用户调用工单接口应返回 403。 */
    @Test
    void tenantUserWithoutWorkOrderPermissionsShouldReturn403() throws Exception {
        String userToken = loginTenant("T0001", "tenant_user");

        assertThat(postJson("/tenant/api/work-order/page", userToken, "tenant", null, "{}")
                .path("code").asInt()).isEqualTo(403);
        assertThat(postJson("/tenant/api/work-order/detail", userToken, "tenant", null, """
                {"orderUid": "00000000000000000000000000000999"}
                """).path("code").asInt()).isEqualTo(403);
        assertThat(postJson("/tenant/api/work-order/create", userToken, "tenant", "REQ-403", """
                {"customerUid": "%s", "title": "无权限"}
                """.formatted(T1_CUSTOMER_1_UID)).path("code").asInt()).isEqualTo(403);
        assertThat(postJson("/tenant/api/work-order/update", userToken, "tenant", null, """
                {"orderUid": "00000000000000000000000000000999", "title": "无权限"}
                """).path("code").asInt()).isEqualTo(403);
    }

    /** 并发生成工单号不应重复。 */
    @Test
    void workOrderNoGeneratorShouldProduceUniqueNumbersConcurrently() throws Exception {
        int threads = 30;
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        Set<String> generated = ConcurrentHashMap.newKeySet();

        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            List<Future<String>> futures = new ArrayList<>(threads);
            for (int i = 0; i < threads; i++) {
                Callable<String> task = () -> {
                    ready.countDown();
                    start.await();
                    String no = workOrderNoGenerator.nextOrderNo("T0001");
                    generated.add(no);
                    return no;
                };
                futures.add(pool.submit(task));
            }
            ready.await();
            start.countDown();
            for (Future<String> future : futures) {
                assertThat(future.get()).hasSize(16);
            }
        }
        assertThat(generated).hasSize(threads);
    }

    /** 租户端登录并返回 token。 */
    private String loginTenant(String tenantCode, String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/account/api/tenant/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tenantCode": "%s",
                                  "username": "%s",
                                  "password": "admin123"
                                }
                                """.formatted(tenantCode, username)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode login = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(login.path("code").asInt()).isZero();
        return login.path("data").path("tokenValue").asString();
    }

    /** 发送带登录态与可选 X-Request-Id 的 POST 请求。 */
    private JsonNode postJson(String path, String token, String clientCode, String requestId, String body)
            throws Exception {
        MockHttpServletRequestBuilder request = post(path)
                .header("satoken", token)
                .header("client-code", clientCode)
                .contentType(MediaType.APPLICATION_JSON);
        if (requestId != null) {
            request.header("X-Request-Id", requestId);
        }
        if (body != null) {
            request.content(body);
        }
        MvcResult result = mockMvc.perform(request)
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}
