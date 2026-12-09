package com.legoshop.security;

import com.legoshop.dto.EmployeeSessionDTO;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.enums.PermissionKey;
import com.legoshop.repository.AccountSessionRepository;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.Mockito.mockStatic;

class SecureExecutorTest {
    private final SessionManagerService sessions = SessionManagerService.getInstance();

    @AfterEach
    void logOut() {
        sessions.logout();
    }

    @Test
    void queuedCommandCannotRunUnderANewerLoginForTheSameEmployee() {
        var original = new EmployeeSessionDTO();
        original.setEmployeeId(7);
        original.setPermissions(List.of(PermissionKey.CATEGORY_DELETE.name()));
        sessions.login(original);

        var replacement = new EmployeeSessionDTO();
        replacement.setEmployeeId(7);
        replacement.setPermissions(original.getPermissions());
        sessions.login(replacement);

        var result = SecureExecutor.executeSafeBusResult(original, PermissionKey.CATEGORY_DELETE,
                () -> fail("The command belongs to the previous login"));
        assertEquals(BUSOperationResult.UNAUTHORIZED, result.getCode());
    }

    @Test
    void checksReloginUsingTheAccountId() {
        var session = new EmployeeSessionDTO();
        session.setEmployeeId(7);
        session.setAccountId(12);
        session.setPermissions(List.of(PermissionKey.CATEGORY_DELETE.name()));
        sessions.login(session);

        UUID token = UUID.randomUUID();
        session.setSessionId(token);
        try (var repository = mockStatic(AccountSessionRepository.class)) {
            repository.when(() -> AccountSessionRepository.isActive(12, token)).thenReturn(false);
            var result = SecureExecutor.executeSafeBusResult(session, PermissionKey.CATEGORY_DELETE,
                    () -> fail("Expired sessions must not execute commands"));
            assertEquals(BUSOperationResult.REQUIRE_RELOGIN, result.getCode());
            repository.verify(() -> AccountSessionRepository.isActive(12, token));
        } finally {
            session.setSessionId(null);
        }
    }

    @Test
    void rejectsAnActionWithoutPermissionBeforeAccessingTheDatabase() {
        var session = new EmployeeSessionDTO();
        session.setPermissions(List.of());
        sessions.login(session);

        var result = SecureExecutor.executeSafeBusResult(session, PermissionKey.CATEGORY_DELETE,
                () -> fail("Unauthorized action must not execute"));
        assertEquals(BUSOperationResult.UNAUTHORIZED, result.getCode());
    }
}
