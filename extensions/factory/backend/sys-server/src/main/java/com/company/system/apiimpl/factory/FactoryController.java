package com.company.system.apiimpl.factory;

import com.company.system.apiimpl.web.ApiEnvelope;
import com.company.system.apiimpl.web.RequiresPermission;
import com.company.system.application.factory.FactoryActions;
import com.company.system.application.factory.FactoryQuery;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/factory")
public class FactoryController {
    private final FactoryQuery query;
    private final FactoryActions actions;

    public FactoryController(FactoryQuery query, FactoryActions actions) {
        this.query = query;
        this.actions = actions;
    }

    @GetMapping("/board")
    @RequiresPermission("factory.read")
    public ApiEnvelope<Map<String, Object>> board() {
        return ApiEnvelope.ok(query.board());
    }

    // 审批与跟单使用不同的权限范围，授权在加载目标行后分别判断。
    @PostMapping("/action")
    @RequiresPermission("factory.read")
    public ApiEnvelope<FactoryActions.Result> action(@RequestBody Map<String, Object> input) {
        return ApiEnvelope.ok(actions.apply(input));
    }
}
