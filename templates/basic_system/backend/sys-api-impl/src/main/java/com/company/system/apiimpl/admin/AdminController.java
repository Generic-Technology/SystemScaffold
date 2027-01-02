package com.company.system.apiimpl.admin;

import com.company.system.api.admin.AdminApi;
import com.company.system.api.admin.AdminApi.*;
import com.company.system.apiimpl.web.ApiEnvelope;
import com.company.system.apiimpl.web.RequiresPermission;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@RequiresPermission("access.manage")
public class AdminController {
    private final AdminApi api;

    public AdminController(AdminApi api) {
        this.api = api;
    }

    @GetMapping("/directory")
    public ApiEnvelope<DirectoryResponse> directory() {
        return ApiEnvelope.ok(api.directory(new DirectoryRequest()));
    }

    @PutMapping("/organization")
    public ApiEnvelope<SavedResponse> renameOrganization(@RequestBody OrganizationRequest body) {
        return ApiEnvelope.ok(api.renameOrganization(body));
    }

    @PostMapping("/departments")
    public ApiEnvelope<SavedResponse> addDepartment(@RequestBody DepartmentInput body) {
        return ApiEnvelope.ok(api.saveDepartment(new DepartmentRequest(null, body)));
    }

    @PutMapping("/departments/{id}")
    public ApiEnvelope<SavedResponse> updateDepartment(@PathVariable("id") UUID id, @RequestBody DepartmentInput body) {
        return ApiEnvelope.ok(api.saveDepartment(new DepartmentRequest(id, body)));
    }

    @PostMapping("/positions")
    public ApiEnvelope<SavedResponse> addPosition(@RequestBody PositionInput body) {
        return ApiEnvelope.ok(api.savePosition(new PositionRequest(null, body)));
    }

    @PutMapping("/positions/{id}")
    public ApiEnvelope<SavedResponse> updatePosition(@PathVariable("id") UUID id, @RequestBody PositionInput body) {
        return ApiEnvelope.ok(api.savePosition(new PositionRequest(id, body)));
    }

    @PostMapping("/users")
    public ApiEnvelope<SavedResponse> addUser(@RequestBody UserInput body) {
        return ApiEnvelope.ok(api.saveUser(new UserRequest(null, body)));
    }

    @PutMapping("/users/{id}")
    public ApiEnvelope<SavedResponse> updateUser(@PathVariable("id") UUID id, @RequestBody UserInput body) {
        return ApiEnvelope.ok(api.saveUser(new UserRequest(id, body)));
    }

    @PostMapping("/roles")
    public ApiEnvelope<SavedResponse> addRole(@RequestBody RoleInput body) {
        return ApiEnvelope.ok(api.saveRole(new RoleRequest(null, body)));
    }

    @PutMapping("/roles/{id}")
    public ApiEnvelope<SavedResponse> updateRole(@PathVariable("id") UUID id, @RequestBody RoleInput body) {
        return ApiEnvelope.ok(api.saveRole(new RoleRequest(id, body)));
    }
}
