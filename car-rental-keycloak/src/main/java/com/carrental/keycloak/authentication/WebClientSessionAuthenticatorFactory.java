package com.carrental.keycloak.authentication;

import java.util.List;
import org.keycloak.Config;
import org.keycloak.authentication.Authenticator;
import org.keycloak.authentication.AuthenticatorFactory;
import org.keycloak.models.AuthenticationExecutionModel.Requirement;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.provider.ProviderConfigProperty;

/** Đăng ký nhánh khôi phục phiên web trước subflow đăng nhập chính. */
public final class WebClientSessionAuthenticatorFactory implements AuthenticatorFactory {
    @Override public String getId() { return "car-rental-web-client-session"; }
    @Override public Authenticator create(KeycloakSession session) { return new WebClientSessionAuthenticator(); }
    @Override public String getDisplayType() { return "Car Rental Web Client Session"; }
    /** Không ghi nhận xác minh mật khẩu mới khi dùng lại phiên. */
    @Override public String getReferenceCategory() { return null; }
    @Override public boolean isConfigurable() { return false; }
    @Override public Requirement[] getRequirementChoices() {
        return new Requirement[] {Requirement.ALTERNATIVE, Requirement.DISABLED};
    }
    @Override public boolean isUserSetupAllowed() { return false; }
    @Override public String getHelpText() { return "Resume only a completed login of the current web client."; }
    @Override public List<ProviderConfigProperty> getConfigProperties() { return List.of(); }
    @Override public void init(Config.Scope config) { }
    @Override public void postInit(KeycloakSessionFactory factory) { }
    @Override public void close() { }
}
