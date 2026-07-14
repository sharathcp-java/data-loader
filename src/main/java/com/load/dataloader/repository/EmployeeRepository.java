package com.load.dataloader.repository;

import com.load.dataloader.model.Employee;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.util.List;

@Repository
public class EmployeeRepository {

    private final JdbcTemplate jdbcTemplate;

    public EmployeeRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void saveAll(List<Employee> employees) {

        String sql = """
                INSERT INTO employee (
                    employee_id,
                    first_name,
                    last_name,
                    email,
                    department,
                    salary,
                    joining_date
                )
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;

        jdbcTemplate.batchUpdate(
                sql,
                employees,
                1000,
                (preparedStatement, employee) -> {

                    preparedStatement.setLong(
                            1,
                            employee.getEmployeeId()
                    );

                    preparedStatement.setString(
                            2,
                            employee.getFirstName()
                    );

                    preparedStatement.setString(
                            3,
                            employee.getLastName()
                    );

                    preparedStatement.setString(
                            4,
                            employee.getEmail()
                    );

                    preparedStatement.setString(
                            5,
                            employee.getDepartment()
                    );

                    preparedStatement.setBigDecimal(
                            6,
                            employee.getSalary()
                    );

                    preparedStatement.setDate(
                            7,
                            Date.valueOf(employee.getJoiningDate())
                    );
                }
        );
    }
}