package com.vitormrock.finagent.security;

import com.vitormrock.finagent.domain.FamilyAccount;
import com.vitormrock.finagent.domain.FamilyAccountService;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Resolve com segurança a conta familiar (FamilyAccount) associada ao usuário autenticado na requisição.
 */
@Component
public class AuthenticatedUserProvider {

    private final FamilyAccountService familyAccountService;
    private final PasswordEncoder passwordEncoder;

    public AuthenticatedUserProvider(FamilyAccountService familyAccountService, PasswordEncoder passwordEncoder) {
        this.familyAccountService = familyAccountService;
        this.passwordEncoder = passwordEncoder;
    }

    public FamilyAccount getAuthenticatedAccount() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            throw new AuthenticationCredentialsNotFoundException("Usuário não autenticado");
        }
        String username = auth.getName();
        return familyAccountService.resolveOrProvisionUser(
                username,
                passwordEncoder.encode("test-provisioned-placeholder")
        );
    }
}
