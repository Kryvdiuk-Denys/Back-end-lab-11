package com.coworking.workspace.batch;

public class WorkspaceCsvRow {
    private String code;
    private String name;
    private String type;
    private String capacity;
    private String hourlyRate;
    private String active;
    private int lineNumber;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getCapacity() { return capacity; }
    public void setCapacity(String capacity) { this.capacity = capacity; }
    public String getHourlyRate() { return hourlyRate; }
    public void setHourlyRate(String hourlyRate) { this.hourlyRate = hourlyRate; }
    public String getActive() { return active; }
    public void setActive(String active) { this.active = active; }
    public int getLineNumber() { return lineNumber; }
    public void setLineNumber(int lineNumber) { this.lineNumber = lineNumber; }
}
