package dadic.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.security.ViewContext;
import dadic.common.web.ManualController;

class ManualControllerTest {

    private static final List<String> SHARED = List.of("portal", "search", "words", "domains", "terms", "code-values",
            "bis-terms", "tables", "advices", "excel-errors", "my-requests", "profile");
    private static final List<String> OPERATOR_ONLY = List.of("drafts", "approvals", "users", "companies");

    @Test
    void approverAndAdminGetOperatorManualForEveryMenu() {
        for (String menu : SHARED) {
            assertEquals(menu + "-operator.pdf", manualFor("ADMIN", menu));
            assertEquals(menu + "-operator.pdf", manualFor("APPROVER", menu));
        }
        for (String menu : OPERATOR_ONLY) {
            assertEquals(menu + "-operator.pdf", manualFor("APPROVER", menu));
        }
    }

    @Test
    void othersGetUserManualOnly() {
        for (String menu : SHARED) {
            assertEquals(menu + "-user.pdf", manualFor("USER", menu));
            assertEquals(menu + "-user.pdf", manualFor(null, menu));
        }
        for (String menu : OPERATOR_ONLY) {
            assertThrows(ResponseStatusException.class, () -> manualFor("USER", menu));
        }
    }

    @Test
    void unknownMenuIsNotFound() {
        assertThrows(ResponseStatusException.class, () -> manualFor("ADMIN", "unknown"));
    }

    private String manualFor(String role, String menu) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(ViewContext.ATTR, new ViewContext(1L, "id", "name", false, role, "C1", "co",
                List.of(), List.of(), Set.of(), "/manuals/" + menu));
        Resource resource = new ManualController().manual(menu, request).getBody();
        assertTrue(resource.exists(), menu);
        return resource.getFilename();
    }
}
