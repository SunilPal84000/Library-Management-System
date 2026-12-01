package com.library.service;

import com.library.entity.ActivityLog;
import com.library.entity.User;
import com.library.repository.ActivityLogRepository;
import com.library.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ActivityLogService {

    private final ActivityLogRepository activityLogRepository;
    private final UserRepository userRepository;

    public ActivityLogService(ActivityLogRepository activityLogRepository, UserRepository userRepository) {
        this.activityLogRepository = activityLogRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void log(String userEmail, String action, String module, String details) {
        User user = null;
        if (userEmail != null && !userEmail.isBlank()) {
            user = userRepository.findByEmailIgnoreCase(userEmail).orElse(null);
        }
        activityLogRepository.save(new ActivityLog(user, action, module, "127.0.0.1", details));
    }
}
