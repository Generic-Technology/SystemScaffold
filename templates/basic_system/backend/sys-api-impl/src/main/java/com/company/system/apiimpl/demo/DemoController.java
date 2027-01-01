package com.company.system.apiimpl.demo;

import com.company.system.api.demo.*;
import com.company.system.apiimpl.web.ApiEnvelope;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/demos")
public final class DemoController {
    private final DemoApi api;

    public DemoController(DemoApi api) {
        this.api = api;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiEnvelope<DemoResponse> create(@RequestBody CreateDemoRequest body) {
        return ApiEnvelope.ok(api.create(body));
    }

    @GetMapping
    public ApiEnvelope<List<DemoResponse>> list() {
        return ApiEnvelope.ok(api.list(new ListDemosRequest()).items());
    }

    @GetMapping("/{id}")
    public ApiEnvelope<DemoResponse> get(@PathVariable("id") UUID id) {
        return ApiEnvelope.ok(api.get(new GetDemoRequest(id)));
    }

    @PutMapping("/{id}")
    public ApiEnvelope<DemoResponse> update(@PathVariable("id") UUID id, @RequestBody CreateDemoRequest body) {
        return ApiEnvelope.ok(api.update(new UpdateDemoRequest(id, body.name(), body.description())));
    }

    @DeleteMapping("/{id}")
    public ApiEnvelope<Void> delete(@PathVariable("id") UUID id) {
        api.delete(new DeleteDemoRequest(id));
        return ApiEnvelope.ok(null);
    }
}
