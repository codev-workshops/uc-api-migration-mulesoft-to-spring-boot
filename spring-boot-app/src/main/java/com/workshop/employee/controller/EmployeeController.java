package com.workshop.employee.controller;

import java.util.List;

import com.workshop.employee.exception.ApiException;
import com.workshop.employee.service.GoalsService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/employee/{employeeId}")
public class EmployeeController {

    private final GoalsService goals;

    public EmployeeController(GoalsService goals) {
        this.goals = goals;
    }

    @GetMapping("/goals")
    public List<String> goals(@PathVariable String employeeId) {
        return goals.goalsFor(employeeId);
    }

    @GetMapping({"/learning-status", "/next-pay-date", "/pto/balance"})
    public void pendingEmployeeEndpoint() {
        throw notImplemented();
    }

    @PostMapping("/pto/schedule")
    public void pendingPtoScheduling() {
        throw notImplemented();
    }

    private ApiException notImplemented() {
        return new ApiException(HttpStatus.NOT_IMPLEMENTED, "NOT_IMPLEMENTED", "Endpoint not implemented in phase 1");
    }
}
