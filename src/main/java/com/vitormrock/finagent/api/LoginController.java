package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.FamilyAccount;
import com.vitormrock.finagent.domain.FamilyAccountService;
import com.vitormrock.finagent.domain.SplitMode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Páginas de entrada, cadastro multi-família com lista dinâmica de moradores (/register) e
 * aceite obrigatório do Termo de União no primeiro acesso (/union-terms) na identidade "Casa em Dia".
 */
@RestController
public class LoginController {

    private static final String SHARED_STYLES = """
            * { box-sizing: border-box; margin: 0; padding: 0; }
            body {
              min-height: 100vh;
              display: flex;
              align-items: center;
              justify-content: center;
              padding: 1.25rem;
              background-color: #14110F;
              color: #F7F3EF;
              font-family: 'Plus Jakarta Sans', Inter, system-ui, -apple-system, sans-serif;
              line-height: 1.5;
            }
            .card {
              width: 100%;
              max-width: 490px;
              background: #1F1A17;
              border: 1px solid #352D28;
              border-radius: 1.35rem;
              padding: 1.85rem 1.75rem;
              box-shadow: 0 24px 52px rgba(0, 0, 0, 0.55);
            }
            .brand {
              display: flex;
              align-items: center;
              gap: 0.85rem;
              margin-bottom: 1.25rem;
            }
            .badge {
              width: 44px;
              height: 44px;
              border-radius: 0.9rem;
              background: linear-gradient(135deg, #C96442, #D9A04E);
              display: flex;
              align-items: center;
              justify-content: center;
              font-weight: 800;
              font-size: 1.25rem;
              color: #14110F;
              flex-shrink: 0;
            }
            h1 { font-size: 1.3rem; font-weight: 800; color: #F7F3EF; letter-spacing: -0.01em; }
            .sub { font-size: 0.88rem; color: #C4B8AE; margin-top: 0.1rem; }
            .illustration-wrap {
              border-radius: 1rem;
              overflow: hidden;
              border: 1px solid #352D28;
              margin-bottom: 1rem;
              background: #27211D;
            }
            .illustration-wrap img {
              display: block;
              width: 100%;
              height: auto;
              object-fit: cover;
            }
            .quote-box {
              background: rgba(201, 100, 66, 0.12);
              border-left: 4px solid #C96442;
              border-radius: 0.75rem;
              padding: 0.9rem 1rem;
              margin-bottom: 1.15rem;
              font-size: 0.95rem;
              font-weight: 600;
              color: #F7F3EF;
            }
            .alert {
              padding: 0.75rem 0.95rem;
              border-radius: 0.8rem;
              font-size: 0.88rem;
              font-weight: 600;
              margin-bottom: 1rem;
            }
            .alert-error {
              background: rgba(201, 100, 66, 0.18);
              border: 1px solid #C96442;
              color: #FBD3C4;
            }
            .alert-ok {
              background: rgba(56, 161, 105, 0.18);
              border: 1px solid #38A169;
              color: #B9F2D0;
            }
            label.field-label {
              display: block;
              font-size: 0.85rem;
              font-weight: 600;
              color: #E2D8CF;
              margin-bottom: 0.35rem;
            }
            .field { margin-bottom: 0.95rem; }
            input[type="text"], input[type="password"], select {
              width: 100%;
              background: #14110F;
              border: 1px solid #3A312B;
              border-radius: 0.8rem;
              padding: 0.78rem 0.95rem;
              color: #F7F3EF;
              font-size: 0.95rem;
              outline: none;
              transition: border-color 0.15s;
            }
            input[type="text"]:focus, input[type="password"]:focus, select:focus {
              border-color: #C96442;
            }
            .members-box {
              background: #14110F;
              border: 1px solid #3A312B;
              border-radius: 0.95rem;
              padding: 0.9rem;
              margin-bottom: 1rem;
            }
            .member-row {
              display: flex;
              align-items: center;
              gap: 0.5rem;
              margin-bottom: 0.55rem;
            }
            .member-row input {
              background: #1F1A17;
            }
            .btn-remove-member {
              padding: 0.65rem 0.8rem;
              border-radius: 0.7rem;
              border: 1px solid #3A312B;
              background: #27211D;
              color: #FBD3C4;
              font-weight: 700;
              cursor: pointer;
              flex-shrink: 0;
            }
            .btn-add-member {
              width: 100%;
              padding: 0.6rem 0.8rem;
              border-radius: 0.7rem;
              border: 1px dashed #D9A04E;
              background: rgba(217, 160, 78, 0.08);
              color: #D9A04E;
              font-size: 0.88rem;
              font-weight: 700;
              cursor: pointer;
              margin-top: 0.25rem;
            }
            .btn-add-member:hover { background: rgba(217, 160, 78, 0.15); }
            .terms-check {
              display: flex;
              align-items: flex-start;
              gap: 0.7rem;
              background: #14110F;
              border: 1px solid #3A312B;
              border-radius: 0.85rem;
              padding: 0.85rem 0.95rem;
              margin-bottom: 1.1rem;
              cursor: pointer;
              font-size: 0.9rem;
              color: #E2D8CF;
            }
            .terms-check input[type="checkbox"] {
              width: 20px;
              height: 20px;
              margin-top: 0.15rem;
              accent-color: #38A169;
              flex-shrink: 0;
              cursor: pointer;
            }
            button.btn-primary {
              width: 100%;
              padding: 0.9rem 1rem;
              border: none;
              border-radius: 0.85rem;
              background: #C96442;
              color: #FFFDFB;
              font-weight: 700;
              font-size: 0.98rem;
              cursor: pointer;
              transition: background 0.15s, opacity 0.15s;
            }
            button.btn-primary:hover:not(:disabled) { background: #D97553; }
            button.btn-primary:disabled { opacity: 0.45; cursor: not-allowed; }
            .footer-link {
              margin-top: 1.15rem;
              text-align: center;
              font-size: 0.9rem;
              color: #C4B8AE;
            }
            .footer-link a {
              color: #D9A04E;
              font-weight: 700;
              text-decoration: none;
            }
            .footer-link a:hover { text-decoration: underline; }
            """;

    private final FamilyAccountService accountService;
    private final PasswordEncoder passwordEncoder;
    private final SecurityContextRepository securityContextRepository;

    public LoginController(
            FamilyAccountService accountService,
            PasswordEncoder passwordEncoder,
            SecurityContextRepository securityContextRepository
    ) {
        this.accountService = accountService;
        this.passwordEncoder = passwordEncoder;
        this.securityContextRepository = securityContextRepository;
    }

    @GetMapping(value = "/login", produces = MediaType.TEXT_HTML_VALUE)
    public String loginPage(
            @RequestParam(name = "error", required = false) String error,
            @RequestParam(name = "logout", required = false) String logout
    ) {
        String alertBlock = "";
        if (error != null) {
            alertBlock = "<div class=\"alert alert-error\">Usuário ou senha incorretos. Tente novamente.</div>";
        } else if (logout != null) {
            alertBlock = "<div class=\"alert alert-ok\">Você saiu da sua conta com segurança.</div>";
        }

        return """
                <!DOCTYPE html>
                <html lang="pt-BR">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0, viewport-fit=cover" />
                  <title>Entrar — Casa em Dia</title>
                  <meta name="theme-color" content="#14110F" />
                  <link rel="manifest" href="/manifest.json" />
                  <link rel="icon" type="image/svg+xml" href="/icons/icon.svg" />
                  <link rel="apple-touch-icon" sizes="180x180" href="/icons/apple-touch-icon.png" />
                  <style>%s</style>
                </head>
                <body>
                  <div class="card">
                    <div class="brand">
                      <div class="badge">⌂</div>
                      <div>
                        <h1>Casa em Dia</h1>
                        <div class="sub">Contas organizadas em família e em paz</div>
                      </div>
                    </div>
                    %s
                    <form method="post" action="/login">
                      <div class="field">
                        <label class="field-label" for="username">Seu usuário</label>
                        <input id="username" name="username" type="text" autocomplete="username" required autofocus />
                      </div>
                      <div class="field">
                        <label class="field-label" for="password">Sua senha</label>
                        <input id="password" name="password" type="password" autocomplete="current-password" required />
                      </div>
                      <button type="submit" class="btn-primary">Entrar no Painel</button>
                    </form>
                    <div class="footer-link">
                      Primeira vez aqui? <a href="/register">Criar conta da nossa casa</a>
                    </div>
                  </div>
                </body>
                </html>
                """.formatted(SHARED_STYLES, alertBlock);
    }

    @GetMapping(value = "/register", produces = MediaType.TEXT_HTML_VALUE)
    public String registerPage(@RequestParam(name = "error", required = false) String error) {
        String alertBlock = "";
        if (error != null && !error.isBlank()) {
            alertBlock = "<div class=\"alert alert-error\">" + escapeHtml(error) + "</div>";
        }

        return """
                <!DOCTYPE html>
                <html lang="pt-BR">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0, viewport-fit=cover" />
                  <title>Criar Conta — Casa em Dia</title>
                  <meta name="theme-color" content="#14110F" />
                  <link rel="manifest" href="/manifest.json" />
                  <link rel="icon" type="image/svg+xml" href="/icons/icon.svg" />
                  <style>%s</style>
                </head>
                <body>
                  <div class="card">
                    <div class="brand">
                      <div class="badge">⌂</div>
                      <div>
                        <h1>Começar nossa Casa em Dia</h1>
                        <div class="sub">Sua conta começa zerada, pronta para todos que moram com você</div>
                      </div>
                    </div>

                    <div class="illustration-wrap">
                      <img src="/images/family-union.png" alt="Ilustração de família negra conversando e organizando as contas em união à mesa" />
                    </div>

                    <blockquote class="quote-box">
                      "%s"
                    </blockquote>

                    %s

                    <form method="post" action="/register">
                      <div class="members-box">
                        <label class="field-label">Quem mora e participa das contas da casa?</label>
                        <div id="members-list">
                          <div class="member-row">
                            <input name="memberNames" type="text" placeholder="Morador 1 (Ex: Vitor)" required />
                          </div>
                          <div class="member-row">
                            <input name="memberNames" type="text" placeholder="Morador 2 (Ex: Mãe Leda)" />
                            <button type="button" class="btn-remove-member" onclick="removeMemberRow(this)" title="Remover morador">✕</button>
                          </div>
                        </div>
                        <button type="button" id="btn-add-member" class="btn-add-member">+ Adicionar mais um morador</button>
                      </div>

                      <div class="field">
                        <label class="field-label" for="splitMode">Como vocês preferem dividir as contas?</label>
                        <select id="splitMode" name="splitMode">
                          <option value="CAIXA_UNICO">Caixa Único — Soma tudo que entra, paga tudo e divide o que sobra</option>
                          <option value="SO_CONTAS_DA_CASA">Só Contas da Casa — Cada um mantém sua renda e racha só o que é Da Casa</option>
                        </select>
                      </div>

                      <div class="field">
                        <label class="field-label" for="username">Escolha um usuário de acesso</label>
                        <input id="username" name="username" type="text" minlength="3" autocomplete="username" placeholder="Ex: familia_silva" required />
                      </div>
                      <div class="field">
                        <label class="field-label" for="password">Crie uma senha</label>
                        <input id="password" name="password" type="password" minlength="4" autocomplete="new-password" required />
                      </div>

                      <label class="terms-check" for="acceptedUnionTerms">
                        <input id="acceptedUnionTerms" name="acceptedUnionTerms" type="checkbox" value="true" required />
                        <span>Eu li e concordo em fazer do cuidado com o nosso dinheiro um momento de diálogo, respeito e união.</span>
                      </label>

                      <button id="btn-submit-register" type="submit" class="btn-primary">Aceitar e Criar Nossa Casa</button>
                    </form>

                    <div class="footer-link">
                      Já tem uma conta? <a href="/login">Entrar agora</a>
                    </div>
                  </div>
                  <script>
                    const cb = document.getElementById('acceptedUnionTerms');
                    const btn = document.getElementById('btn-submit-register');
                    const membersList = document.getElementById('members-list');
                    const addMemberBtn = document.getElementById('btn-add-member');

                    function syncBtn() { btn.disabled = !cb.checked; }
                    cb.addEventListener('change', syncBtn);
                    syncBtn();

                    function removeMemberRow(button) {
                      const rows = membersList.querySelectorAll('.member-row');
                      if (rows.length <= 1) return;
                      button.closest('.member-row').remove();
                    }

                    addMemberBtn.addEventListener('click', () => {
                      const idx = membersList.querySelectorAll('.member-row').length + 1;
                      const row = document.createElement('div');
                      row.className = 'member-row';
                      row.innerHTML = '<input name="memberNames" type="text" placeholder="Morador ' + idx + ' (Ex: Tia, Irmão...)" />'
                        + '<button type="button" class="btn-remove-member" onclick="removeMemberRow(this)" title="Remover morador">✕</button>';
                      membersList.appendChild(row);
                      row.querySelector('input').focus();
                    });
                  </script>
                </body>
                </html>
                """.formatted(SHARED_STYLES, FamilyAccount.MANDATORY_UNION_TERMS_QUOTE, alertBlock);
    }

    @PostMapping(value = "/register", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<Void> processRegistration(
            @RequestParam(name = "username", defaultValue = "") String username,
            @RequestParam(name = "password", defaultValue = "") String password,
            @RequestParam(name = "memberNames", required = false) List<String> memberNames,
            @RequestParam(name = "displayName", required = false) String displayName,
            @RequestParam(name = "partnerName", required = false) String partnerName,
            @RequestParam(name = "splitMode", defaultValue = "CAIXA_UNICO") SplitMode splitMode,
            @RequestParam(name = "acceptedUnionTerms", defaultValue = "false") boolean acceptedUnionTerms,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        if (password == null || password.length() < 4) {
            return redirectTo("/register?error=" + encodeParam("A senha deve ter pelo menos 4 caracteres."));
        }

        List<String> resolvedNames = new ArrayList<>();
        if (memberNames != null) {
            for (String name : memberNames) {
                if (name != null && !name.isBlank()) {
                    resolvedNames.add(name.trim());
                }
            }
        }
        if (resolvedNames.isEmpty()) {
            if (displayName != null && !displayName.isBlank()) {
                resolvedNames.add(displayName.trim());
            }
            if (partnerName != null && !partnerName.isBlank()) {
                resolvedNames.add(partnerName.trim());
            }
            if (resolvedNames.isEmpty()) {
                resolvedNames.add("Você");
                resolvedNames.add("Mãe");
            }
        }

        try {
            FamilyAccount created = accountService.registerNewFamily(
                    username,
                    passwordEncoder.encode(password),
                    resolvedNames,
                    splitMode,
                    acceptedUnionTerms
            );

            UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                    created.username(),
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_USER"))
            );
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authToken);
            SecurityContextHolder.setContext(context);
            securityContextRepository.saveContext(context, request, response);

            return redirectTo("/");
        } catch (IllegalArgumentException ex) {
            return redirectTo("/register?error=" + encodeParam(ex.getMessage()));
        }
    }

    @GetMapping(value = "/union-terms", produces = MediaType.TEXT_HTML_VALUE)
    public String unionTermsFirstAccessPage(@RequestParam(name = "error", required = false) String error) {
        String alertBlock = "";
        if (error != null && !error.isBlank()) {
            alertBlock = "<div class=\"alert alert-error\">" + escapeHtml(error) + "</div>";
        }

        return """
                <!DOCTYPE html>
                <html lang="pt-BR">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0, viewport-fit=cover" />
                  <title>Nosso Combinado — Casa em Dia</title>
                  <meta name="theme-color" content="#14110F" />
                  <style>%s</style>
                </head>
                <body>
                  <div class="card">
                    <div class="brand">
                      <div class="badge">⌂</div>
                      <div>
                        <h1>Bem-vindo à Casa em Dia</h1>
                        <div class="sub">Nosso combinado antes de começar</div>
                      </div>
                    </div>

                    <div class="illustration-wrap">
                      <img src="/images/family-union.png" alt="Ilustração de família negra conversando e organizando as contas em união à mesa" />
                    </div>

                    <blockquote class="quote-box">
                      "%s"
                    </blockquote>

                    %s

                    <form method="post" action="/union-terms">
                      <label class="terms-check" for="acceptedUnionTerms">
                        <input id="acceptedUnionTerms" name="acceptedUnionTerms" type="checkbox" value="true" required />
                        <span>Sim! Assumo esse compromisso de parceria e quero começar a organizar nossa casa em paz.</span>
                      </label>
                      <button id="btn-accept-terms" type="submit" class="btn-primary">Aceitar e Entrar na Casa em Dia</button>
                    </form>
                  </div>
                  <script>
                    const cb = document.getElementById('acceptedUnionTerms');
                    const btn = document.getElementById('btn-accept-terms');
                    function syncBtn() { btn.disabled = !cb.checked; }
                    cb.addEventListener('change', syncBtn);
                    syncBtn();
                  </script>
                </body>
                </html>
                """.formatted(SHARED_STYLES, FamilyAccount.MANDATORY_UNION_TERMS_QUOTE, alertBlock);
    }

    @PostMapping(value = "/union-terms", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<Void> acceptUnionTerms(
            @RequestParam(name = "acceptedUnionTerms", defaultValue = "false") boolean acceptedUnionTerms,
            Authentication authentication
    ) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return redirectTo("/login");
        }
        try {
            accountService.acceptUnionTerms(authentication.getName(), acceptedUnionTerms);
            return redirectTo("/");
        } catch (IllegalArgumentException ex) {
            return redirectTo("/union-terms?error=" + encodeParam(ex.getMessage()));
        }
    }

    private ResponseEntity<Void> redirectTo(String location) {
        HttpHeaders headers = new HttpHeaders();
        headers.setLocation(URI.create(location));
        return new ResponseEntity<>(headers, HttpStatus.FOUND);
    }

    private String encodeParam(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private String escapeHtml(String input) {
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
