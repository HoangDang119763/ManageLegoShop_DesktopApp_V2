package com.legoshop.security;

import com.legoshop.repository.AccountSessionRepository;
import com.legoshop.util.AppMessages;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
public class AccountSessionMonitor {
    private static final Logger log = LoggerFactory.getLogger(AccountSessionMonitor.class);

    @Scheduled(fixedDelayString = "${app.session.check-interval-seconds}", timeUnit = TimeUnit.SECONDS)
    public void check() {
        var sessions = SessionManagerService.getInstance();
        var session = sessions.currentSession();
        if (session == null || session.getSessionId() == null) {
            return;
        }
        try {
            if (!AccountSessionRepository.heartbeat(session.getAccountId(), session.getSessionId())) {
                sessions.forceLogout(session, AppMessages.FORCE_RELOGIN);
            }
        } catch (DataAccessException error) {
            log.warn("Could not check the active account session", error);
        }
    }
}
