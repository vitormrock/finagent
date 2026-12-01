# AGENTS.md — FinAgent (Controle Financeiro Unificado + Consultor IA)

## 1. Visão do Produto
O **FinAgent** é uma aplicação web responsiva (PWA) com backend em Java 21 para gestão financeira unificada entre duas pessoas (Usuário + Mãe), com:
- Consolidação de múltiplas rendas em datas distintas (dias 28, 01 e 05) + Vale Alimentação (VA).
- Controle de despesas fixas, variáveis (edição de centavos) e parcelamentos com projeção de quitação.
- Divisão automática 50/50 da sobra livre mensal.
- Simulador de compras ("Posso comprar?") e simulador de aumento de salário futuro.
- Agente Consultor Financeiro via Spring AI (Gemini) com Tool Calling real sobre o banco de dados.

## 2. Stack Tecnológica Obrigatória
- **Linguagem:** Java 21 (usar `record` para DTOs, pattern matching e recursos modernos).
- **Framework:** Spring Boot 3.4+ (Web, Data JPA, Validation).
- **IA:** Spring AI integrado à API do Gemini (chave via variável de ambiente `GEMINI_API_KEY`).
- **Banco de Dados:** PostgreSQL (via `docker-compose.yml`) com versionamento de schema via **Flyway** (`src/main/resources/db/migration`). Para testes automatizados, usar H2 em modo PostgreSQL ou Testcontainers.
- **Frontend:** HTML/CSS/JS responsivo servido estaticamente em `src/main/resources/static/` (PWA com `manifest.json`), mantendo fielmente o design e a experiência de `docs/prototype.html`.
- **Build:** Maven (`pom.xml`).

## 3. Regras de Arquitetura e Código Limpo (Nível Sênior)
- **Pacote base:** `com.vitormrock.finagent`
- **Estrutura modular:**
  - `domain/` — Entidades, Value Objects e serviços de regra pura (`BudgetCalculatorService`).
  - `api/` — Controllers REST enxutos, DTOs (`record`) e `GlobalExceptionHandler` (`@RestControllerAdvice`).
  - `ai/` — Configuração do `ChatClient`, System Prompt e classe `FinancialTools` com métodos anotados com `@Tool`.
  - `persistence/` — Repositórios JPA.
- **PROIBIDO usar `double` ou `float` para valores monetários.** Usar SEMPRE `java.math.BigDecimal` com escala 2 e `RoundingMode.HALF_UP`.
- **Zero regra de negócio em Controller.** Controllers apenas validam entrada (`@Valid`), delegam para Services e retornam DTOs.
- **Segurança:** Nunca commitar chaves de API ou senhas no código ou no `application.yml`. Ler sempre de variáveis de ambiente.

## 4. Regras de Negócio e Matemática (Contrato de Testes)
Todas as contas devem respeitar estritamente estas regras:
1. **Renda Total** = Soma das Entradas em Dinheiro + Benefício (Vale Alimentação).
2. **Regra do Vale Alimentação (VA):** O VA cobre prioritariamente despesas da categoria `ALIMENTACAO`. O que exceder o VA sai do caixa em dinheiro.
3. **Total de Despesas** = Soma de todas as despesas ativas do mês.
4. **Sobra Livre Mensal** = Renda Total - Total de Despesas.
5. **Divisão 50/50** = Sobra Livre Mensal dividida por 2 (arredondamento `HALF_UP`, escala 2).
6. **Projeção Sem Parcelas Específicas:** Deve permitir calcular o cenário excluindo despesas marcadas como `excludeInProjection = true`.

### Cenário Oficial de Aceitação (Massa de Dados 11/26 — Deve existir em Teste Unitário)
- **Entradas:**
  - Mãe Entrada 1 (Dia 28): `300.00` (valor original `900.00`, desconto banco)
  - Mãe Entrada 2 (Dia 28): `650.00`
  - Meu Salário (Dia 01): `2100.00`
  - Mãe Salário (Dia 01): `2000.00`
  - Mãe Extra (Dia 05): `500.00`
  - Vale Alimentação (Benefício): `500.00`
  - **Total Esperado de Entradas:** `6050.00` (`5550.00` dinheiro + `500.00` VA)
- **Despesas:**
  - Moradia/Educação/Essenciais: Aluguel `2300.00`, Comida/Mercado `500.00` (coberto pelo VA), Luz `300.00`, Faculdade `215.18`, Internet `120.00`, TIM `48.00` (Subtotal: `3483.18`)
  - Saúde/Rotina/Assinaturas: Academia `158.00`, Dentista Mãe `140.00`, Barbeiro `120.00`, YouTube/Gemini `36.00` (Subtotal: `454.00`)
  - Compras/Parcelamentos: Stela Mãe `250.00` (`excludeInProjection=true`), Roupa Stella `185.00`, Joia Tia Carla `149.90` (`excludeInProjection=true`), Boticário `90.00` (`excludeInProjection=true`) (Subtotal: `674.90`)
  - **Total Esperado de Despesas:** `4612.08`
- **Resultados Esperados nos Testes:**
  - Sobra Livre Atual: `1437.92`
  - Divisão 50/50 Atual: `718.96` para cada
  - Despesas Projetadas (sem as 3 parcelas de `489.90`): `4122.18`
  - Sobra Livre Projetada: `1927.82`
  - Divisão 50/50 Projetada: `963.91` para cada

## 5. Contratos REST Previstos
- `GET /api/budget/{yearMonth}` — Retorna entradas, despesas, totais calculados, divisão 50/50 e projeção.
- `PATCH /api/expenses/{id}` — Atualiza valor (centavos), status pago (`paid`) ou descrição.
- `POST /api/expenses` — Cria nova despesa (com opção de abater da metade individual ou do caixa unificado).
- `POST /api/simulate/purchase` — Simula impacto de uma compra (ex: Shampoo R$ 65,00) retornando semáforo (`SAFE`, `CAUTION`, `DANGER`) e novo saldo.
- `POST /api/simulate/salary` — Simula aumento de salário e sugere alocação 50/30/20 da sobra extra.
- `POST /api/chat` — Conversa com o Consultor IA (Spring AI) capaz de invocar `@Tool` para consultar saldo, atualizar conta de luz, lançar despesa e simular cenários.

## 6. Fluxo Obrigatório do Agente
- Antes de concluir qualquer tarefa, execute `mvn test` e garanta que 100% dos testes passem.
- Não invente bibliotecas desnecessárias nem quebre o visual definido em `docs/prototype.html`.
- Responda e comente regras de negócio em português (PT-BR), mantendo nomes de classes, métodos e variáveis em inglês.