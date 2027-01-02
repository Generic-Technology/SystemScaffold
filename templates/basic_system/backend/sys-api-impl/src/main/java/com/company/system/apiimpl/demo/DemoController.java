package com.company.system.apiimpl.demo;

import com.company.system.api.demo.*;
import com.company.system.apiimpl.web.ApiEnvelope;
import com.company.system.apiimpl.web.RequiresPermission;
import com.fasterxml.jackson.annotation.JsonSetter;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/demos")
public class DemoController {
    private final DemoApi api;

    public DemoController(DemoApi api) {
        this.api = api;
    }

    @PostMapping
    @RequiresPermission("demo.create")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiEnvelope<DemoResponse> create(@RequestBody Body body) {
        return ApiEnvelope.ok(api.create(new CreateDemoRequest(body.fields())));
    }

    @GetMapping
    @RequiresPermission("demo.read")
    public ApiEnvelope<List<DemoResponse>> list() {
        return ApiEnvelope.ok(api.list(new ListDemosRequest()).items());
    }

    @GetMapping("/{id}")
    @RequiresPermission("demo.read")
    public ApiEnvelope<DemoResponse> get(@PathVariable("id") UUID id) {
        return ApiEnvelope.ok(api.get(new GetDemoRequest(id)));
    }

    @PutMapping("/{id}")
    @RequiresPermission("demo.update")
    public ApiEnvelope<DemoResponse> update(@PathVariable("id") UUID id, @RequestBody Body body) {
        return ApiEnvelope.ok(api.update(new UpdateDemoRequest(id, body.fields())));
    }

    @DeleteMapping("/{id}")
    @RequiresPermission("demo.delete")
    public ApiEnvelope<Void> delete(@PathVariable("id") UUID id) {
        api.delete(new DeleteDemoRequest(id));
        return ApiEnvelope.ok(null);
    }

    // 仅绑定允许修改的字段。是否提交金额由反序列化过程记录，不能由客户端指定。
    public static final class Body {
        public String name;
        public String description;
        private BigDecimal cost;
        private BigDecimal profit;
        private boolean costSupplied;
        private boolean profitSupplied;

        @JsonSetter("cost")
        void cost(BigDecimal value) {
            cost = value;
            costSupplied = true;
        }

        @JsonSetter("profit")
        void profit(BigDecimal value) {
            profit = value;
            profitSupplied = true;
        }

        DemoFields fields() {
            return new DemoFields(name, description, cost, profit, costSupplied, profitSupplied);
        }
    }
}
