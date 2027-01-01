package com.company.system.application.service.demo;

import com.company.system.application.result.ApplicationResult;

import java.util.List;

public record ListDemosResult(List<DemoResult> items) implements ApplicationResult {
}
