package ru.kpk.authservice.dto;

public class UpdateProfileRequest {
    private String displayName;
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }

    private String email;

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
}