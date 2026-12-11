package com.fixguild.web;

import com.fixguild.account.security.LoginAttemptGuard;
import com.fixguild.common.enums.ClientCode;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * M3 工单高并发与请求幂等专项测试。
 *
 * <p>严格验证 M3 验收标准：
 * <ul>
 *   <li>100 个线程同时接单，恰好 1 个成功；</li>
 *   <li>100 个线程同时创建工单，工单号零重复且无连接池死锁；</li>
 *   <li>同一 {@code requestId} 并发与连续重复创建 10 次，仅产生 1 条工单。</li>
 * </ul>
 * </p>
 *
 * @author litanyu
 * @since 2026-12-11
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class WorkOrderConcurrencyTest {

    /** 种子数据：T0001 客户一。 */
    private static final String T1_CUSTOMER_1_UID = "00000000000000000000000000000501";

    /** 种子数据：T0001 技师一。 */
    private static final String T1_TECH_1_UID = "00000000000000000000000000000401";

    /** MockMvc 测试客户端。 */
    @Autowired
    private MockMvc mockMvc;

    /** JSON 序列化工具。 */
    @Autowired
    private ObjectMapper objectMapper;

    /** 登录失败锁定器。 */
    @Autowired
    private LoginAttemptGuard loginAttemptGuard;

    /** JDBC 工具。 */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** 清理并发测试产生的全部工单表记录。 */
    @AfterEach
    void cleanUp() {
        jdbcTemplate.execute("DELETE FROM work_order_command");
        jdbcTemplate.execute("DELETE FROM work_order_dispatch");
        jdbcTemplate.execute("DELETE FROM work_order_attachment");
        jdbcTemplate.execute("DELETE FROM work_order_log");
        jdbcTemplate.execute("DELETE FROM work_order");
        jdbcTemplate.execute("DELETE FROM work_order_seq");
        jdbcTemplate.execute("UPDATE technician SET current_order_count = 0, max_order_count = 5, status = 1");

        loginAttemptGuard.clear(ClientCode.TENANT, "T0001", "tenant_admin");
        loginAttemptGuard.clear(ClientCode.TECHNICIAN, "T0001", "technician");
    }

    /** 100 线程同时对同一已派单工单发起接单，仅 1 个成功，其余返回 409 或 400，且仅写 1 条接单日志。 */
    @Test
    void concurrent100AcceptShouldSucceedExactlyOnce() throws Exception {
        String tenantToken = loginTenant("T0001", "tenant_admin");
        String techToken = loginTechnician("T0001", "technician");

        JsonNode created = postJson("/tenant/api/work-order/create", tenantToken, "tenant", "REQ-C100-CREATE", """
                {"customerUid": "%s", "title": "100 并发接单压测"}
                """.formatted(T1_CUSTOMER_1_UID));
        assertThat(created.path("code").asInt()).isZero();
        String orderUid = created.path("data").path("orderUid").asString();

        JsonNode assigned = postJson("/tenant/api/work-order/assign", tenantToken, "tenant", "REQ-C100-ASSIGN", """
                {"orderUid": "%s", "technicianUid": "%s"}
                """.formatted(orderUid, T1_TECH_1_UID));
        assertThat(assigned.path("code").asInt()).isZero();

        int threads = 100;
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger rejectedCount = new AtomicInteger();

        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            List<Future<Integer>> futures = new ArrayList<>(threads);
            for (int i = 0; i < threads; i++) {
                final String reqId = "REQ-C100-ACCEPT-" + i;
                Callable<Integer> task = () -> {
                    ready.countDown();
                    start.await();
                    JsonNode resp = postJson("/technician/api/work-order/accept",
                            techToken, "technician", reqId, """
                                    {"orderUid": "%s"}
                                    """.formatted(orderUid));
                    int code = resp.path("code").asInt();
                    if (code == 0) {
                        successCount.incrementAndGet();
                    } else if (code == 409 || code == 400) {
                        rejectedCount.incrementAndGet();
                    }
                    return code;
                };
                futures.add(pool.submit(task));
            }
            ready.await();
            start.countDown();
            for (Future<Integer> future : futures) {
                int code = future.get();
                assertThat(code).isIn(0, 400, 409);
            }
        }

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(rejectedCount.get()).isEqualTo(threads - 1);

        String dbStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM work_order WHERE uid = ?", String.class, orderUid);
        Integer dbVersion = jdbcTemplate.queryForObject(
                "SELECT version FROM work_order WHERE uid = ?", Integer.class, orderUid);
        Integer acceptLogCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM work_order_log WHERE action = 'ACCEPT'", Integer.class);
        Integer dispatchStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM work_order_dispatch", Integer.class);

        assertThat(dbStatus).isEqualTo("ACCEPTED");
        assertThat(dbVersion).isEqualTo(2);
        assertThat(acceptLogCount).isEqualTo(1);
        assertThat(dispatchStatus).isEqualTo(2);
    }

    /** 100 线程同时创建工单，全部成功且生成的工单号完全不重复。 */
    @Test
    void concurrent100CreateShouldProduce100UniqueOrderNos() throws Exception {
        String tenantToken = loginTenant("T0001", "tenant_admin");

        int threads = 100;
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        Set<String> orderNos = ConcurrentHashMap.newKeySet();

        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            List<Future<JsonNode>> futures = new ArrayList<>(threads);
            for (int i = 0; i < threads; i++) {
                final int idx = i;
                Callable<JsonNode> task = () -> {
                    ready.countDown();
                    start.await();
                    return postJson("/tenant/api/work-order/create",
                            tenantToken, "tenant", "REQ-C100-NEW-" + idx, """
                                    {
                                      "customerUid": "%s",
                                      "title": "并发创建工单-%d"
                                    }
                                    """.formatted(T1_CUSTOMER_1_UID, idx));
                };
                futures.add(pool.submit(task));
            }
            ready.await();
            start.countDown();
            for (Future<JsonNode> future : futures) {
                JsonNode resp = future.get();
                assertThat(resp.path("code").asInt()).isZero();
                String orderNo = resp.path("data").path("orderNo").asString();
                assertThat(orderNo).hasSize(16);
                orderNos.add(orderNo);
            }
        }

        assertThat(orderNos).hasSize(threads);
        Integer totalRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM work_order WHERE tenant_id = 'T0001'", Integer.class);
        assertThat(totalRows).isEqualTo(threads);
    }

    /** 同一 requestId 并发与连续重复创建 10 次，仅产生 1 条工单且重放返回一致结果。 */
    @Test
    void duplicateRequestId10TimesShouldCreateOnlyOneWorkOrder() throws Exception {
        String tenantToken = loginTenant("T0001", "tenant_admin");

        // 1. 10 线程并发提交同一个 requestId
        int concurrentThreads = 10;
        CountDownLatch ready = new CountDownLatch(concurrentThreads);
        CountDownLatch start = new CountDownLatch(1);
        Set<String> returnedUids = ConcurrentHashMap.newKeySet();
        AtomicInteger okCount = new AtomicInteger();

        try (ExecutorService pool = Executors.newFixedThreadPool(concurrentThreads)) {
            List<Future<Integer>> futures = new ArrayList<>(concurrentThreads);
            for (int i = 0; i < concurrentThreads; i++) {
                Callable<Integer> task = () -> {
                    ready.countDown();
                    start.await();
                    JsonNode resp = postJson("/tenant/api/work-order/create",
                            tenantToken, "tenant", "REQ-DUP-CONC-10", """
                                    {"customerUid": "%s", "title": "并发重复幂等工单"}
                                    """.formatted(T1_CUSTOMER_1_UID));
                    int code = resp.path("code").asInt();
                    if (code == 0) {
                        okCount.incrementAndGet();
                        returnedUids.add(resp.path("data").path("orderUid").asString());
                    }
                    return code;
                };
                futures.add(pool.submit(task));
            }
            ready.await();
            start.countDown();
            for (Future<Integer> future : futures) {
                // 首次或重放返回 0，处理中并发冲突返回 409
                assertThat(future.get()).isIn(0, 409);
            }
        }

        assertThat(okCount.get()).isGreaterThanOrEqualTo(1);
        assertThat(returnedUids).hasSize(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM work_order WHERE tenant_id = 'T0001'", Integer.class))
                .isEqualTo(1);

        // 2. 顺序重复提交同一 requestId 10 次，全部返回相同 orderUid/orderNo 且不新增工单
        String expectedUid = null;
        String expectedNo = null;
        for (int i = 0; i < 10; i++) {
            JsonNode resp = postJson("/tenant/api/work-order/create",
                    tenantToken, "tenant", "REQ-DUP-SEQ-10", """
                            {"customerUid": "%s", "title": "顺序重复幂等工单"}
                            """.formatted(T1_CUSTOMER_1_UID));
            assertThat(resp.path("code").asInt()).isZero();
            String uid = resp.path("data").path("orderUid").asString();
            String orderNo = resp.path("data").path("orderNo").asString();
            if (expectedUid == null) {
                expectedUid = uid;
                expectedNo = orderNo;
            } else {
                assertThat(uid).isEqualTo(expectedUid);
                assertThat(orderNo).isEqualTo(expectedNo);
            }
        }

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM work_order WHERE tenant_id = 'T0001'", Integer.class))
                .isEqualTo(2);
    }

    private String loginTenant(String tenantCode, String username) throws Exception {
        return login("/account/api/tenant/login", """
                {"tenantCode": "%s", "username": "%s", "password": "admin123"}
                """.formatted(tenantCode, username));
    }

    private String loginTechnician(String tenantCode, String username) throws Exception {
        return login("/account/api/technician/login", """
                {"tenantCode": "%s", "username": "%s", "password": "admin123"}
                """.formatted(tenantCode, username));
    }

    private String login(String path, String body) throws Exception {
        MvcResult result = mockMvc.perform(post(path)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(json.path("code").asInt()).isZero();
        return json.path("data").path("tokenValue").asString();
    }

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
