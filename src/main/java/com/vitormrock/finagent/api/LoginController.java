package com.vitormrock.finagent.api;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Página pública de login (GET /login) alinhada à identidade visual escura do FinAgent PWA.
 */
@RestController
public class LoginController {

    @GetMapping(value = "/login", produces = MediaType.TEXT_HTML_VALUE)
    public String loginPage(
            @RequestParam(name = "error", required = false) String error,
            @RequestParam(name = "logout", required = false) String logout
    ) {
        String alertBlock = "";
        if (error != null) {
            alertBlock = """
                    <div class="alert alert-error">Usuário ou senha inválidos. Verifique suas credenciais.</div>
                    """;
        } else if (logout != null) {
            alertBlock = """
                    <div class="alert alert-ok">Sessão encerrada com segurança.</div>
                    """;
        }

        return """
                <!DOCTYPE html>
                <html lang="pt-BR">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0, viewport-fit=cover" />
                  <title>Entrar — FinAgent</title>
                  <meta name="theme-color" content="#09090b" />
                  <link rel="manifest" href="/manifest.json" />
                  <link rel="icon" type="image/svg+xml" href="/icons/icon.svg" />
                  <link rel="apple-touch-icon" sizes="180x180" href="/icons/apple-touch-icon.png" />
                  <style>
                    * { box-sizing: border-box; margin: 0; padding: 0; }
                    body {
                      min-height: 100vh;
                      display: flex;
                      align-items: center;
                      justify-content: center;
                      padding: 1.25rem;
                      background: radial-gradient(circle at top, #131b2e 0%%, #09090b 55%%);
                      color: #f4f4f5;
                      font-family: Inter, system-ui, -apple-system, sans-serif;
                    }
                    .card {
                      width: 100%%;
                      max-width: 390px;
                      background: #101014;
                      border: 1px solid #27272a;
                      border-radius: 1.25rem;
                      padding: 2rem 1.75rem;
                      box-shadow: 0 24px 48px rgba(0, 0, 0, 0.55);
                    }
                    .brand {
                      display: flex;
                      align-items: center;
                      gap: 0.75rem;
                      margin-bottom: 1.5rem;
                    }
                    .badge {
                      width: 42px;
                      height: 42px;
                      border-radius: 0.85rem;
                      background: linear-gradient(135deg, #10b981, #4f46e5);
                      display: flex;
                      align-items: center;
                      justify-content: center;
                      font-weight: 800;
                      font-size: 1.2rem;
                      color: #fff;
                    }
                    h1 { font-size: 1.15rem; font-weight: 700; color: #fff; }
                    .sub { font-size: 0.78rem; color: #a1a1aa; margin-top: 0.15rem; }
                    .alert {
                      padding: 0.7rem 0.85rem;
                      border-radius: 0.75rem;
                      font-size: 0.8rem;
                      font-weight: 500;
                      margin-bottom: 1rem;
                    }
                    .alert-error {
                      background: rgba(244, 63, 94, 0.14);
                      border: 1px solid rgba(244, 63, 94, 0.35);
                      color: #fda4af;
                    }
                    .alert-ok {
                      background: rgba(16, 185, 129, 0.14);
                      border: 1px solid rgba(16, 185, 129, 0.35);
                      color: #6ee7b7;
                    }
                    label {
                      display: block;
                      font-size: 0.75rem;
                      font-weight: 600;
                      color: #a1a1aa;
                      margin-bottom: 0.4rem;
                    }
                    .field { margin-bottom: 1rem; }
                    input {
                      width: 100%%;
                      background: #09090b;
                      border: 1px solid #27272a;
                      border-radius: 0.75rem;
                      padding: 0.75rem 0.9rem;
                      color: #fff;
                      font-size: 0.92rem;
                      outline: none;
                      transition: border-color 0.15s;
                    }
                    input:focus { border-color: #10b981; }
                    button {
                      width: 100%%;
                      margin-top: 0.35rem;
                      padding: 0.82rem 1rem;
                      border: none;
                      border-radius: 0.8rem;
                      background: #10b981;
                      color: #09090b;
                      font-weight: 700;
                      font-size: 0.9rem;
                      cursor: pointer;
                      transition: background 0.15s;
                    }
                    button:hover { background: #34d399; }
                  </style>
                </head>
                <body>
                  <div class="card">
                    <div class="brand">
                      <div class="badge">$</div>
                      <div>
                        <h1>FinAgent</h1>
                        <div class="sub">Controle Unificado • Acesso Protegido</div>
                      </div>
                    </div>
                    %s
                    <form method="post" action="/login">
                      <div class="field">
                        <label for="username">Usuário</label>
                        <input id="username" name="username" type="text" autocomplete="username" required autofocus />
                      </div>
                      <div class="field">
                        <label for="password">Senha</label>
                        <input id="password" name="password" type="password" autocomplete="current-password" required />
                      </div>
                      <button type="submit">Entrar no Painel</button>
                    </form>
                  </div>
                </body>
                </html>
                """.formatted(alertBlock);
    }
}
