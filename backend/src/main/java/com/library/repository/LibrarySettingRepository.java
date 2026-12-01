package com.library.repository;

import com.library.entity.LibrarySetting;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LibrarySettingRepository extends JpaRepository<LibrarySetting, Long> {
    Optional<LibrarySetting> findByKey(String key);
}
