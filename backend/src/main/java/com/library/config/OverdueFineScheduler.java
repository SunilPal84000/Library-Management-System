package com.library.config;

import com.library.service.IssueReturnService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OverdueFineScheduler {

    private static final Logger log = LoggerFactory.getLogger(OverdueFineScheduler.class);
    private final IssueReturnService issueReturnService;

    public OverdueFineScheduler(IssueReturnService issueReturnService) {
        this.issueReturnService = issueReturnService;
    }

    /**
     * Automatically detects expired book loans and applies/updates pending late fines.
     */
    @Scheduled(fixedDelay = 3600000, initialDelay = 15000)
    public void syncExpiredBookFines() {
        try {
            int updated = issueReturnService.syncOverdueFines();
            if (updated > 0) {
                log.info("OverdueFineScheduler updated/created {} automatic overdue fine record(s).", updated);
            }
        } catch (Exception ex) {
            log.warn("OverdueFineScheduler skipped run due to transient error: {}", ex.getMessage());
        }
    }
}
