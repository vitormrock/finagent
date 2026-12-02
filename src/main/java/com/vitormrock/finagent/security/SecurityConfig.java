package com.vitormrock.finagent.security;

import com.vitormrock.finagent.domain.FamilyAccount;
import com.vitormrock.finagent.domain.FamilyAccountService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * Configuração de segurança multi-família "Casa em Dia":
 * - Autenticação persistida em banco (family_users) com conta bootstrap via APP_USERNAME/APP_PASSWORD.
 * - Exige aceite explícito do Termo de União no cadastro (/register) ou primeiro acesso (/union-terms).
 * - Isola sessões e retorna 401 para chamadas fetch() não autenticadas em /api/**.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public ApplicationRunner bootstrapDefaultUserRunner(
            FamilyAccountService accountService,
            PasswordEncoder passwordEncoder,
            @Value("${finagent.security.username}") String defaultUsername,
            @Value("${finagent.security.password}") String defaultPassword
    ) {
        return args -> accountService.ensureBootstrapAccountExists(
                defaultUsername,
                passwordEncoder.encode(defaultPassword)
        );
    }

    @Bean
    public UserDetailsService userDetailsService(FamilyAccountService accountService) {
        return username -> accountService.findByUsername(username)
                .map(account -> User.builder()
                        .username(account.username())
                        .password(account.passwordHash())
                        .roles("USER")
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado: " + username));
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            FamilyAccountService accountService,
            SecurityContextRepository securityContextRepository
    ) throws Exception {
        OncePerRequestFilter unionTermsFilter = new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(
                    HttpServletRequest request,
                    HttpServletResponse response,
                    FilterChain filterChain
            ) throws ServletException, IOException {
                String path = request.getRequestURI();
                if (path != null && isProtectedByUnionTerms(path)) {
                    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                    if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
                        Optional<FamilyAccount> existing = accountService.findByUsername(auth.getName());
                        if (existing.isPresent() && !existing.get().unionTermsAccepted()) {
                            if (path.startsWith("/api/")) {
                                response.setStatus(HttpStatus.FORBIDDEN.value());
                                response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                                response.getWriter().write(
                                        "{\"status\":403,\"error\":\"Forbidden\",\"message\":\"Aceite o Termo de União antes de acessar o painel.\"}"
                                );
                                return;
                            }
                            response.sendRedirect("/union-terms");
                            return;
                        }
                    }
                }
                filterChain.doFilter(request, response);
            }

            private boolean isProtectedByUnionTerms(String path) {
                return "/".equals(path) || "/index.html".equals(path) || path.startsWith("/api/");
            }
        };

        http
                .csrf(AbstractHttpConfigurer::disable)
                .securityContext(sc -> sc.securityContextRepository(securityContextRepository))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/login",
                                "/register",
                                "/manifest.json",
                                "/sw.js",
                                "/icons/**",
                                "/images/**",
                                "/health"
                        ).permitAll()
                        .requestMatchers("/union-terms", "/", "/index.html", "/api/**").authenticated()
                        .anyRequest().authenticated()
                )
                .exceptionHandling(ex -> ex
                        .defaultAuthenticationEntryPointFor(
                                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                                request -> request.getRequestURI() != null && request.getRequestURI().startsWith("/api/")
                        )
                        .defaultAuthenticationEntryPointFor(
                                new LoginUrlAuthenticationEntryPoint("/login"),
                                request -> request.getRequestURI() == null || !request.getRequestURI().startsWith("/api/")
                        )
                )
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .successHandler((request, response, authentication) -> {
                            boolean accepted = accountService.findByUsername(authentication.getName())
                                    .map(FamilyAccount::unionTermsAccepted)
                                    .orElse(false);
                            response.sendRedirect(accepted ? "/" : "/union-terms");
                        })
                        .failureUrl("/login?error")
                        .permitAll()
                )
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout")
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID")
                        .permitAll()
                )
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                )
                .addFilterAfter(unionTermsFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
