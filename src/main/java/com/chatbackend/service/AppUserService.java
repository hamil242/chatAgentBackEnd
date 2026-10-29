package com.chatbackend.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.chatbackend.dao.AppUser;
import com.chatbackend.repository.AppUserRepository;

@Service
public class AppUserService {

    private final AppUserRepository appUserRepository;

    public AppUserService(AppUserRepository appUserRepository) {
        this.appUserRepository = appUserRepository;
    }

    @Transactional
    public AppUser findOrCreate(
            String googleSubject,
            String email,
            String displayName) {

        return appUserRepository.findByGoogleSubject(googleSubject)
                .map(existingUser -> {
                    existingUser.recordLogin(email, displayName);
                    return appUserRepository.save(existingUser);
                })
                .orElseGet(() -> appUserRepository.save(
                        new AppUser(googleSubject, email, displayName)));
    }
}