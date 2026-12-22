package com.workshop.employee.service;

import java.util.List;

import com.workshop.employee.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class GoalsService {

    private final JdbcTemplate jdbc;

    public GoalsService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<String> goalsFor(String employeeId) {
        List<String> goals = jdbc.queryForList("""
                SELECT goal FROM employee_goals WHERE employee_id = ? ORDER BY id
                """, String.class, employeeId);
        if (goals.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "GOALS_NOT_FOUND", "No goals found for employee " + employeeId);
        }
        return goals;
    }
}
