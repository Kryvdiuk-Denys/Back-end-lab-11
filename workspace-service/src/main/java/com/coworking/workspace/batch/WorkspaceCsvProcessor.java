package com.coworking.workspace.batch;

import com.coworking.workspace.entity.Workspace;
import com.coworking.workspace.repository.WorkspaceRepository;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

@Component
public class WorkspaceCsvProcessor implements ItemProcessor<WorkspaceCsvRow, Workspace> {

    private final WorkspaceRepository workspaceRepository;

    public WorkspaceCsvProcessor(WorkspaceRepository workspaceRepository) {
        this.workspaceRepository = workspaceRepository;
    }

    @Override
    public Workspace process(WorkspaceCsvRow row) {
        String code = required(row.getCode(), "code", row);
        String name = required(row.getName(), "name", row);
        String type = required(row.getType(), "type", row);
        if (!code.matches("^WS-\\d+$")) throw invalid(row, "code must match WS-<digits>");
        if (code.length() > 20 || name.length() > 120 || type.length() > 40) {
            throw invalid(row, "code/name/type exceeds its database column length");
        }

        int capacity;
        BigDecimal hourlyRate;
        boolean active;
        try {
            capacity = Integer.parseInt(required(row.getCapacity(), "capacity", row));
            if (capacity < 1) throw invalid(row, "capacity must be greater than zero");
        } catch (NumberFormatException exception) {
            throw invalid(row, "capacity must be an integer");
        }
        try {
            hourlyRate = new BigDecimal(required(row.getHourlyRate(), "hourlyRate", row));
            if (hourlyRate.compareTo(new BigDecimal("0.01")) < 0) throw invalid(row, "hourlyRate must be at least 0.01");
            if (hourlyRate.stripTrailingZeros().scale() > 2 || hourlyRate.precision() > 10) {
                throw invalid(row, "hourlyRate must fit DECIMAL(10,2)");
            }
            hourlyRate = hourlyRate.setScale(2, RoundingMode.UNNECESSARY);
        } catch (NumberFormatException exception) {
            throw invalid(row, "hourlyRate must be a decimal number");
        }
        String activeValue = required(row.getActive(), "active", row).toLowerCase(Locale.ROOT);
        if (!activeValue.equals("true") && !activeValue.equals("false")) {
            throw invalid(row, "active must be true or false");
        }
        active = Boolean.parseBoolean(activeValue);

        Workspace workspace = workspaceRepository.findByCode(code).orElse(null);
        if (workspace == null) {
            workspace = new Workspace();
            workspace.setCode(code);
            workspace.setName(name);
            workspace.setType(type);
            workspace.setCapacity(capacity);
            workspace.setHourlyRate(hourlyRate);
            workspace.setActive(active);
            return workspace;
        }
        if (name.equals(workspace.getName()) && type.equals(workspace.getType())
                && Integer.valueOf(capacity).equals(workspace.getCapacity())
                && hourlyRate.compareTo(workspace.getHourlyRate()) == 0
                && active == workspace.isActive()) {
            return null;
        }
        workspace.setName(name);
        workspace.setType(type);
        workspace.setCapacity(capacity);
        workspace.setHourlyRate(hourlyRate);
        workspace.setActive(active);
        return workspace;
    }

    private static String required(String value, String field, WorkspaceCsvRow row) {
        if (value == null || value.isBlank()) throw invalid(row, field + " is required");
        return value.trim();
    }

    private static WorkspaceCsvValidationException invalid(WorkspaceCsvRow row, String message) {
        return new WorkspaceCsvValidationException("line " + row.getLineNumber() + ": " + message);
    }
}
