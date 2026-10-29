package com.chatbackend.dao;

import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;

public class AppUserListener {

    @PrePersist
    public void beforeInsert(AppUser user) {
        user.initializeTimestamps();
    }

    @PreUpdate
    public void beforeUpdate(AppUser user) {
        user.initializeTimestamps();
    }
}
