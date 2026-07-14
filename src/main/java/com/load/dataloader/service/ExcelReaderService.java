package com.load.dataloader.service;

import com.load.dataloader.model.Employee;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;

import java.math.BigDecimal;

import java.time.LocalDate;
import java.time.ZoneId;

import java.util.ArrayList;
import java.util.List;

@Service
public class ExcelReaderService {

    public List<Employee> readEmployees(String filePath) {

        List<Employee> employees = new ArrayList<>();

        File file = new File(filePath);

        try (FileInputStream inputStream = new FileInputStream(file);
             Workbook workbook = WorkbookFactory.create(inputStream)) {

            Sheet sheet = workbook.getSheetAt(0);

            // Start from row 1 because row 0 contains headers
            for (int rowNumber = 1;
                 rowNumber <= sheet.getLastRowNum();
                 rowNumber++) {

                Row row = sheet.getRow(rowNumber);

                if (row == null || isRowEmpty(row)) {
                    continue;
                }

                Employee employee = mapRowToEmployee(row);

                employees.add(employee);
            }

        } catch (IOException exception) {

            throw new RuntimeException(
                    "Failed to read Excel file: " + filePath,
                    exception
            );
        }

        return employees;
    }


    private Employee mapRowToEmployee(Row row) {

        Employee employee = new Employee();

        employee.setEmployeeId(
                getLongValue(row.getCell(0))
        );

        employee.setFirstName(
                getStringValue(row.getCell(1))
        );

        employee.setLastName(
                getStringValue(row.getCell(2))
        );

        employee.setEmail(
                getStringValue(row.getCell(3))
        );

        employee.setDepartment(
                getStringValue(row.getCell(4))
        );

        employee.setSalary(
                getBigDecimalValue(row.getCell(5))
        );

        employee.setJoiningDate(
                getLocalDateValue(row.getCell(6))
        );

        return employee;
    }


    private Long getLongValue(Cell cell) {

        if (cell == null) {
            return null;
        }

        if (cell.getCellType() == CellType.NUMERIC) {
            return (long) cell.getNumericCellValue();
        }

        String value = cell.getStringCellValue().trim();

        return Long.valueOf(value);
    }


    private String getStringValue(Cell cell) {

        if (cell == null) {
            return null;
        }

        return switch (cell.getCellType()) {

            case STRING ->
                    cell.getStringCellValue().trim();

            case NUMERIC ->
                    String.valueOf(cell.getNumericCellValue());

            case BOOLEAN ->
                    String.valueOf(cell.getBooleanCellValue());

            default ->
                    "";
        };
    }


    private BigDecimal getBigDecimalValue(Cell cell) {

        if (cell == null) {
            return null;
        }

        if (cell.getCellType() == CellType.NUMERIC) {

            return BigDecimal.valueOf(
                    cell.getNumericCellValue()
            );
        }

        return new BigDecimal(
                cell.getStringCellValue().trim()
        );
    }


    private LocalDate getLocalDateValue(Cell cell) {

        if (cell == null) {
            return null;
        }

        if (cell.getCellType() == CellType.NUMERIC
                && DateUtil.isCellDateFormatted(cell)) {

            return cell
                    .getDateCellValue()
                    .toInstant()
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate();
        }

        return LocalDate.parse(
                cell.getStringCellValue().trim()
        );
    }


    private boolean isRowEmpty(Row row) {

        for (Cell cell : row) {

            if (cell != null &&
                    cell.getCellType() != CellType.BLANK) {

                return false;
            }
        }

        return true;
    }
}