package com.company.system;

import com.company.system.apiimpl.demo.DemoApiImpl;
import com.company.system.apiimpl.demo.DemoController;
import com.company.system.apiimpl.web.ApiExceptionHandler;
import com.company.system.apiimpl.web.JsonConfiguration;
import com.company.system.apiimpl.web.RequestTraceFilter;
import com.company.system.application.exception.InvalidInputException;
import com.company.system.application.security.Actor;
import com.company.system.application.security.AuditTrail;
import com.company.system.application.security.CurrentActor;
import com.company.system.application.security.Grant;
import com.company.system.application.service.demo.impl.DemoApplicationServiceImpl;
import com.company.system.domain.exception.DomainException;
import com.company.system.domain.model.demo.Demo;
import com.company.system.domain.repository.demo.DemoRepository;
import com.company.system.domain.repository.demo.DemoScope;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(DemoController.class)
@ContextConfiguration(classes = { DemoController.class, DemoApiImpl.class, DemoApplicationServiceImpl.class,
        DemoWebTest.MemoryRepository.class, ApiExceptionHandler.class, RequestTraceFilter.class, JsonConfiguration.class })
class DemoWebTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired MemoryRepository repository;

    private final Actor admin = Actor.admin(UUID.randomUUID(), UUID.randomUUID());

    @BeforeEach
    void setUp() {
        repository.records.clear();
        CurrentActor.bind(admin);
    }

    @AfterEach
    void tearDown() {
        CurrentActor.clear();
        AuditTrail.clear();
    }

    @Test
    void roundTripAndNotFound() throws Exception {
        var response = mvc.perform(post("/api/demos").contentType(MediaType.APPLICATION_JSON)
                        .header("X-Request-Id", "request-1").content("{\"name\":\"  新建  \"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Request-Id", "request-1"))
                .andExpect(jsonPath("$.traceId").value("request-1"))
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.name").value("新建"))
                .andExpect(jsonPath("$.data.description").value(""))
                .andExpect(jsonPath("$.data.updatedAt").isString())
                .andReturn().getResponse();
        assertNull(MDC.get("traceId"));
        String id = json.readTree(response.getContentAsByteArray()).at("/data/id").asText();
        String path = "/api/demos/" + id;
        mvc.perform(get("/api/demos")).andExpect(jsonPath("$.data[0].id").value(id));
        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"修改\",\"description\":\"完成\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(id));
        mvc.perform(get(path)).andExpect(jsonPath("$.data.name").value("修改"))
                .andExpect(jsonPath("$.data.description").value("完成"));
        mvc.perform(delete(path)).andExpect(status().isOk()).andExpect(jsonPath("$.code").value("OK"));
        mvc.perform(get(path)).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(delete(path)).andExpect(status().isNotFound());
        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"已删除\"}"))
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"name\":\"   \"}", "{\"name\":123}", "{\"name\":true}",
            "{\"name\":\"ok\",\"id\":1}", "{\"name\":\"ok\"}{}", "{bad"})
    void invalidJsonAndFieldsUseTheSameEnvelope(String input) throws Exception {
        mvc.perform(post("/api/demos").contentType(MediaType.APPLICATION_JSON).content(input)
                        .header("X-Request-Id", "invalid value"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.traceId").value(org.hamcrest.Matchers.matchesPattern("[0-9a-f-]{36}")));
    }

    @Test
    void translatesDomainValidationToApplicationErrorAndBadRequest() throws Exception {
        for (var request : List.of(post("/api/demos"), put("/api/demos/{id}", UUID.randomUUID()))) {
            var result = mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"   \"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                    .andExpect(jsonPath("$.message").value("名称须为 1 到 80 个字符"))
                    .andReturn();
            var error = assertInstanceOf(InvalidInputException.class, result.getResolvedException());
            assertInstanceOf(DomainException.class, error.getCause());
        }
    }

    @Test
    void rejectsOversizeFieldsAndInvalidId() throws Exception {
        for (var fields : List.of(Map.of("name", "a".repeat(81)),
                Map.of("name", "n", "description", "a".repeat(501)))) {
            mvc.perform(post("/api/demos").contentType(MediaType.APPLICATION_JSON)
                            .content(json.writeValueAsBytes(fields)))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        }
        mvc.perform(get("/api/demos/invalid")).andExpect(status().isBadRequest());
    }

    @Test
    void scopedPermissionsDoNotLeakAcrossActionsOrRows() throws Exception {
        String path = createWithAmounts();
        Actor colleague = new Actor(UUID.randomUUID(), "同事", admin.departmentId(), List.of(
                new Grant("DEPARTMENT", Set.of(), Set.of("demo.read", "demo.update", "demo.cost")),
                new Grant("SELF", Set.of(), Set.of("demo.delete", "demo.profit"))));
        CurrentActor.bind(colleague);

        mvc.perform(get("/api/demos")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].editable").value(true))
                .andExpect(jsonPath("$.data[0].deletable").value(false))
                .andExpect(jsonPath("$.data[0].costVisible").value(true))
                .andExpect(jsonPath("$.data[0].profitVisible").value(false))
                .andExpect(jsonPath("$.data[0].cost").value(12.34))
                .andExpect(jsonPath("$.data[0].profit").doesNotExist());
        mvc.perform(get(path)).andExpect(status().isOk()).andExpect(jsonPath("$.data.profit").doesNotExist());
        mvc.perform(delete(path)).andExpect(status().isForbidden());
        mvc.perform(post("/api/demos").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"未授权新增\"}"))
                .andExpect(status().isForbidden());

        AuditTrail.clear();
        for (String amount : List.of("42", "null")) {
            mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"不能改\",\"profit\":" + amount + "}"))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
        assertNull(AuditTrail.current());
        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"仅改名称\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.cost").value(12.34))
                .andExpect(jsonPath("$.data.profit").doesNotExist())
                .andExpect(jsonPath("$.data.ownerId").value(admin.id().toString()));
        assertThat(AuditTrail.current().detail()).doesNotContain("仅改名称", "cost", "profit");
        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"清空成本\",\"cost\":null}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.cost").doesNotExist());
        CurrentActor.bind(admin);
        mvc.perform(get(path)).andExpect(jsonPath("$.data.profit").value(-7.89))
                .andExpect(jsonPath("$.data.cost").doesNotExist());
    }

    @Test
    void ownAndCustomDepartmentsAreUnitedButOtherDepartmentsStayHidden() throws Exception {
        String hidden = createWithAmounts();
        UUID customDepartment = UUID.randomUUID();
        CurrentActor.bind(Actor.admin(UUID.randomUUID(), customDepartment));
        String visible = createWithAmounts();
        Actor reader = new Actor(UUID.randomUUID(), "阅读者", UUID.randomUUID(), List.of(
                new Grant("SELF", Set.of(), Set.of("demo.read", "demo.create", "demo.update")),
                new Grant("CUSTOM", Set.of(customDepartment), Set.of("demo.read", "demo.profit")),
                new Grant("ALL", Set.of(), Set.of("demo.delete"))));
        CurrentActor.bind(reader);
        mvc.perform(post("/api/demos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"新建\",\"cost\":0}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/demos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"新建\",\"profit\":null}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/demos").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"本人\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.ownerId").value(reader.id().toString()))
                .andExpect(jsonPath("$.data.departmentId").value(reader.departmentId().toString()))
                .andExpect(jsonPath("$.data.editable").value(true))
                .andExpect(jsonPath("$.data.profitVisible").value(false));
        mvc.perform(get("/api/demos")).andExpect(jsonPath("$.data.length()").value(2));
        mvc.perform(get(visible)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cost").doesNotExist())
                .andExpect(jsonPath("$.data.profit").value(-7.89))
                .andExpect(jsonPath("$.data.editable").value(false))
                .andExpect(jsonPath("$.data.deletable").value(true));
        mvc.perform(put(visible).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"不可改\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(get(hidden)).andExpect(status().isNotFound());
        mvc.perform(put(hidden).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"不可改\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete(hidden)).andExpect(status().isNotFound());
        mvc.perform(delete(visible)).andExpect(status().isOk());
        assertThat(AuditTrail.current().detail()).isEqualTo("删除示例");
    }

    @Test
    void everyOperationRequiresReadPermission() throws Exception {
        String path = createWithAmounts();
        CurrentActor.clear();
        mvc.perform(get("/api/demos")).andExpect(status().isUnauthorized());
        CurrentActor.bind(new Actor(UUID.randomUUID(), "无读取权限", admin.departmentId(), List.of(
                new Grant("ALL", Set.of(), Set.of("demo.create", "demo.update", "demo.delete")))));
        mvc.perform(get("/api/demos")).andExpect(status().isForbidden());
        mvc.perform(get(path)).andExpect(status().isForbidden());
        mvc.perform(post("/api/demos").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"新增\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"编辑\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete(path)).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"cost\":-0.01", "\"profit\":0.001", "\"cost\":100000000000000",
            "\"ownerId\":null", "\"departmentId\":null", "\"costSupplied\":false", "\"profitSupplied\":true"})
    void rejectsInvalidMoneyAndAttemptsToInjectInternalFields(String field) throws Exception {
        String body = "{\"name\":\"测试\"," + field + "}";
        for (var request : List.of(post("/api/demos"), put("/api/demos/{id}", UUID.randomUUID()))) {
            mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    private String createWithAmounts() throws Exception {
        byte[] response = mvc.perform(post("/api/demos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"样例\",\"cost\":12.34,\"profit\":-7.89}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.cost").value(12.34))
                .andExpect(jsonPath("$.data.profit").value(-7.89))
                .andReturn().getResponse().getContentAsByteArray();
        String id = json.readTree(response).at("/data/id").asText();
        assertThat(AuditTrail.current().target()).isEqualTo(UUID.fromString(id));
        assertThat(AuditTrail.current().detail()).contains("cost", "profit").doesNotContain("样例", "12.34", "7.89");
        return "/api/demos/" + id;
    }

    // 常规构建不连接数据库，真实 PostgreSQL 读写由生成系统的端到端验收覆盖。
    static final class MemoryRepository implements DemoRepository {
        private final Map<UUID, Demo> records = new HashMap<>();

        private boolean visible(Demo demo, DemoScope scope) {
            return scope.all() || demo.ownerId().equals(scope.ownerId())
                    || scope.departmentIds().contains(demo.departmentId());
        }

        public Optional<Demo> findById(UUID id, DemoScope scope) {
            return Optional.ofNullable(records.get(id)).filter(demo -> visible(demo, scope));
        }
        public List<Demo> findAll(DemoScope scope) {
            return records.values().stream().filter(demo -> visible(demo, scope)).toList();
        }
        public void insert(Demo demo) { records.put(demo.id(), demo); }
        public Optional<Demo> update(Demo demo, boolean writeCost, boolean writeProfit) {
            return Optional.ofNullable(records.computeIfPresent(demo.id(), (id, current) -> {
                var fields = demo.content();
                return new Demo(id, current.ownerId(), current.departmentId(), new Demo.Content(
                        fields.name(), fields.description(),
                        writeCost ? fields.cost() : current.content().cost(),
                        writeProfit ? fields.profit() : current.content().profit()), demo.updatedAt());
            }));
        }
        public boolean delete(Demo demo) { return records.remove(demo.id(), demo); }
    }
}
