INSERT INTO api_clients (client_id, client_secret)
VALUES ('demo-client', 'demo-secret')
ON CONFLICT DO NOTHING;

INSERT INTO employee_goals (employee_id, goal)
SELECT seed.employee_id, seed.goal
FROM (VALUES
    ('EMP001', 'Build an Agentforce Agent using the new MCP protocol for integrations.'),
    ('EMP001', 'Complete Spring Boot certification by Q3.'),
    ('EMP002', 'Lead the API modernization initiative.')
) AS seed(employee_id, goal)
WHERE NOT EXISTS (
    SELECT 1 FROM employee_goals existing
    WHERE existing.employee_id = seed.employee_id AND existing.goal = seed.goal
);
