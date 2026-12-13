package ru.kpk.authservice.dto;

import ru.kpk.authservice.model.RoleType;
import ru.kpk.authservice.model.UserStatus;

public class UserProfileResponse {
    private String id;
    private String email;
    private RoleType role;
    private UserStatus status;
    private String displayName;

    public UserProfileResponse(String id, String email, RoleType role, UserStatus status) {
        this(id, email, role, status, null);
    }

    public UserProfileResponse(String id, String email, RoleType role, UserStatus status, String displayName) {
        this.displayName = displayName;
        this.id = id;
        this.email = email;
        this.role = role;
        this.status = status;
    }

    public String getDisplayName() { return displayName; }
    public String getId() { return id; }
    public String getEmail() { return email; }
    public RoleType getRole() { return role; }
    public UserStatus getStatus() { return status; }
}