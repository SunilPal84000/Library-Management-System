package com.library.lms.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

@ConfigurationProperties(prefix = "app.library")
public class LibraryProperties {
    private String name = "Apex Central Academic Library";
    private String address = "Knowledge Park III, Institutional Area, Greater Noida, UP - 201306";
    private BigDecimal finePerDay = new BigDecimal("10.00");
    private int defaultIssueDays = 14;
    private int maxBooksPerStudent = 4;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public BigDecimal getFinePerDay() { return finePerDay; }
    public void setFinePerDay(BigDecimal finePerDay) { this.finePerDay = finePerDay; }

    public int getDefaultIssueDays() { return defaultIssueDays; }
    public void setDefaultIssueDays(int defaultIssueDays) { this.defaultIssueDays = defaultIssueDays; }

    public int getMaxBooksPerStudent() { return maxBooksPerStudent; }
    public void setMaxBooksPerStudent(int maxBooksPerStudent) { this.maxBooksPerStudent = maxBooksPerStudent; }
}
