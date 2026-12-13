package ru.kpk.authservice.dto;

import java.util.List;

public class TeacherApplicationRequest {
    private String qualification;
    private List<String> works;

    public String getQualification() { return qualification; }
    public void setQualification(String qualification) { this.qualification = qualification; }
    public List<String> getWorks() { return works; }
    public void setWorks(List<String> works) { this.works = works; }
}