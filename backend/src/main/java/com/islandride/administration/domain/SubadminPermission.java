package com.islandride.administration.domain;

import com.islandride.core.domain.BaseEntity;
import com.islandride.identityaccess.domain.User;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "subadmin_permissions", uniqueConstraints = {
        @UniqueConstraint(name = "uk_subadmin_perm", columnNames = {"user_id", "permission_name"})
})
public class SubadminPermission extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "permission_name", nullable = false, length = 60)
    private String permissionName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "granted_by_user_id")
    private User grantedByUser;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public SubadminPermission() {
    }

    public SubadminPermission(User user, String permissionName, User grantedByUser) {
        this.user = user;
        this.permissionName = permissionName;
        this.grantedByUser = grantedByUser;
        this.createdAt = Instant.now();
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getPermissionName() {
        return permissionName;
    }

    public void setPermissionName(String permissionName) {
        this.permissionName = permissionName;
    }

    public User getGrantedByUser() {
        return grantedByUser;
    }

    public void setGrantedByUser(User grantedByUser) {
        this.grantedByUser = grantedByUser;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

