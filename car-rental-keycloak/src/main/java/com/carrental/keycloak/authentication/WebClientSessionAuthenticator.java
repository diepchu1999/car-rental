package com.carrental.keycloak.authentication;

import org.keycloak.authentication.AuthenticationFlowContext;
import org.keycloak.authentication.authenticators.browser.CookieAuthenticator;
import org.keycloak.models.UserSessionModel;
import org.keycloak.protocol.oidc.OIDCLoginProtocol;
import org.keycloak.services.managers.AuthenticationManager;
import org.keycloak.sessions.AuthenticationSessionModel;

/** ADR-0006, BR-120/129/809: chỉ dùng lại phiên web đã hoàn tất đúng luồng của client. */
final class WebClientSessionAuthenticator extends CookieAuthenticator {
    static final String CUSTOMER = "customer-web";
    static final String EMPLOYEE = "admin-web";
    private static final String COMPLETED_LOGIN = "car-rental.web.completed-login";

    /** Keycloak chuyển client note vào phiên client sau khi hoàn tất các required action. */
    static void markCompletedLogin(AuthenticationSessionModel auth, String clientId, String userId) {
        if (clientId.equals(auth.getClient().getClientId())) {
            auth.setClientNote(COMPLETED_LOGIN, proof(clientId, userId));
        }
    }

    /** Chỉ xét khôi phục trên check-sso. Lượt đăng nhập tương tác đi vào đầy đủ các bước gốc. */
    @Override public void authenticate(AuthenticationFlowContext context) {
        var auth = context.getAuthenticationSession();
        var client = auth.getClient();
        var clientId = client.getClientId();
        if ((!CUSTOMER.equals(clientId) && !EMPLOYEE.equals(clientId))
                || !OIDCLoginProtocol.PROMPT_VALUE_NONE.equals(auth.getClientNote(OIDCLoginProtocol.PROMPT_PARAM))) {
            context.attempted();
            return;
        }

        var realm = context.getRealm();
        var identity = AuthenticationManager.authenticateIdentityCookie(context.getSession(), realm, true);
        if (identity == null || identity.session().getState() != UserSessionModel.State.LOGGED_IN) {
            context.attempted();
            return;
        }

        var user = identity.user();
        var clientSession = identity.session().getAuthenticatedClientSessionByClient(client.getId());
        if (!AuthenticationManager.isClientSessionValid(realm, client, identity.session(), clientSession)
                || !proof(clientId, user.getId()).equals(clientSession.getNote(COMPLETED_LOGIN))) {
            context.attempted();
            return;
        }

        var customer = realm.getRole("CUSTOMER");
        boolean eligible = CUSTOMER.equals(clientId)
                ? user.isEnabled() && customer != null && user.hasRole(customer) && KeycloakCustomerAccounts.hasConsent(user)
                : EmployeeLoginState.isEligible(realm, user);
        if (!eligible) {
            context.attempted();
            return;
        }

        // Giữ cơ chế gốc của Keycloak cho max_age, mức xác thực, kc_action và gắn phiên.
        super.authenticate(context);
    }

    private static String proof(String clientId, String userId) {
        return clientId + ":" + userId;
    }
}
