# FinAgent — Controle Financeiro Unificado + Consultor IA

Aplicação web responsiva (**PWA instalável**) construída em **Java 21 + Spring Boot 3.4 + Spring AI (Gemini) + PostgreSQL 16** para gestão financeira familiar unificada entre duas pessoas (**Usuário + Mãe**), com divisão automática **50/50** da sobra livre mensal, simuladores interativos e agente de IA com **Tool Calling (`@Tool`)** real sobre o banco de dados.

---

## 1. Visão Geral e Regras de Negócio

O **FinAgent** resolve o controle mensal de um orçamento compartilhado onde entradas caem em dias distintos (28, 01 e 05) somadas ao Vale Alimentação (VA):

- **Precisão Monetária Estrita:** `100%` dos cálculos financeiros utilizam `java.math.BigDecimal` com escala `2` e `RoundingMode.HALF_UP` (zero `double` ou `float`).
- **Renda Unificada + Regra do Vale Alimentação (VA):** A renda total soma entradas em dinheiro + benefício VA. O VA cobre prioritariamente despesas da categoria `ALIMENTACAO`; somente o que exceder o VA é abatido do caixa em dinheiro.
- **Divisão Automática 50/50:** Após quitar as despesas do caixa unificado (`UNIFIED`), a sobra livre é dividida igualmente (`50%` para cada). Despesas lançadas com escopo individual (`USER_SHARE` ou `MOTHER_SHARE`) abatem apenas da metade correspondente, mantendo a outra metade intacta.
- **Modo Projeção Sem Parcelas:** Permite simular instantaneamente o alívio mensal excluindo parcelamentos marcados com `excludeInProjection = true` (ex.: Stela, Joia Tia Carla e Boticário = `+R$ 489,90/mês` livres, ou `+R$ 244,95` por pessoa).
- **Simuladores Integrados:**
  - **"Posso Comprar?"**: Avalia qualquer compra antes de passar o cartão com semáforo (`SAFE`, `CAUTION`, `DANGER`), percentual de comprometimento e saldo resultante.
  - **Simulador de Futuro**: Projeta aumentos salariais e sugere alocação inteligente **50 / 30 / 20** sobre o ganho extra mensal (`50%` Reserva de Emergência com projeção de 12 meses, `30%` Metas/Parcelas, `20%` Lazer).
- **Consultor Financeiro IA (Spring AI + Gemini):** Agente conversacional em português conectado às ferramentas reais (`@Tool`) para consultar saldos, editar valores/centavos de contas (como a conta de Luz), lançar despesas e simular cenários sincronizando a tela automaticamente.

---

## 2. Diagrama de Arquitetura

```text
+-----------------------------------------------------------------------------------+
|                      Frontend PWA (HTML5 + Tailwind + JS)                         |
|           manifest.json • Service Worker (sw.js) • Fetch API Assíncrona           |
+-----------------------------------------+-----------------------------------------+
                                          | HTTP / JSON (UTF-8)
                                          v
+-----------------------------------------------------------------------------------+
|                        Camada API REST (com.vitormrock.finagent.api)              |
|  BudgetController • ExpenseController • IncomeController • SimulationController   |
|  ChatController   • DTOs imutáveis (Java 21 record + @Valid) • ExceptionHandler   |
+---------------------+-----------------------------------+-------------------------+
                      |                                   |
                      |                                   v
                      |             +-----------------------------------------------+
                      |             |     Camada IA (com.vitormrock.finagent.ai)    |
                      |             |  FinancialAdvisorService • AiConfig           |
                      |             |  ChatClient (Spring AI + Gemini 2.5 Flash)    |
                      |             |  FinancialTools (@Tool) + ToolExecutionTracker|
                      |             +---------------------+-------------------------+
                      |                                   |
                      v                                   v
+-----------------------------------------------------------------------------------+
|                     Camada de Domínio Puro (com.vitormrock.finagent.domain)       |
|  BudgetService • BudgetCalculatorService • BudgetSimulatorService • Money         |
|  MonthlyBudget • IncomeEntry • ExpenseEntry • BudgetRepository (Porta)            |
|  Regras 100% em BigDecimal (escala 2, RoundingMode.HALF_UP, zero JPA/infra)       |
+-----------------------------------------+-----------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
|               Camada de Persistência (com.vitormrock.finagent.persistence)        |
|  JpaBudgetRepositoryAdapter • Spring Data JPA Repositories • Entidades JPA        |
+-----------------------------------------+-----------------------------------------+
                                          | JDBC / SQL (ddl-auto=validate)
                                          v
+-----------------------------------------------------------------------------------+
|                 PostgreSQL 16 (Docker :5433) + Migrations Flyway                  |
|          V1__create_schema.sql (NUMERIC(12,2)) • V2__seed_2026_11.sql             |
+-----------------------------------------------------------------------------------+
```

---

## 3. Stack Tecnológica

| Camada | Tecnologia |
| :--- | :--- |
| **Linguagem** | Java 21 (`record`, pattern matching `switch`, coleções imutáveis) |
| **Backend Framework** | Spring Boot `3.4.4` (Web, Validation, Data JPA) |
| **Inteligência Artificial** | Spring AI `1.1.2` (`spring-ai-starter-model-google-genai` — Gemini API + `@Tool`) |
| **Banco de Dados & Schema** | PostgreSQL `16` (`docker-compose.yml`) + Flyway (`V1`, `V2`) |
| **Frontend & Mobile** | HTML5 + Tailwind CSS + Vanilla JS + PWA (`manifest.json`, `sw.js`, ícones PNG/SVG) |
| **Testes Automatizados** | JUnit 5 + MockMvc + Mockito + H2 em modo PostgreSQL (`100%` offline) |
| **Build** | Maven Wrapper (`./mvnw`) |

---

## 4. Endpoints REST e Ferramentas da IA (`@Tool`)

### Contratos HTTP REST

| Método | Endpoint | Descrição |
| :--- | :--- | :--- |
| `GET` | `/api/budget/{yearMonth}` | Retorna entradas, despesas, totais, regra do VA, divisão 50/50 e projeção (ex.: `2026-11`). |
| `PATCH` | `/api/expenses/{id}` | Atualiza parcialmente valor em centavos (`amount`), status pago (`paid`) ou descrição. |
| `POST` | `/api/expenses` | Cria nova despesa escolhendo abatimento no caixa unificado (`UNIFIED`) ou metade individual (`USER_SHARE` / `MOTHER_SHARE`). |
| `DELETE` | `/api/expenses/{id}` | Remove uma despesa lançada e retorna o orçamento recalculado. |
| `PATCH` | `/api/incomes/{id}` | Atualiza valor efetivo ou status recebido (`received`) de uma entrada. |
| `POST` | `/api/incomes` | Cria uma nova entrada financeira no período. |
| `DELETE` | `/api/incomes/{id}` | Remove uma entrada financeira e recalcula o mês. |
| `POST` | `/api/simulate/purchase` | Simula o impacto de uma compra retornando semáforo (`SAFE`, `CAUTION`, `DANGER`) e saldos antes/depois. |
| `POST` | `/api/simulate/salary` | Simula aumento salarial futuro e calcula alocação `50/30/20` sobre a sobra extra. |
| `POST` | `/api/chat` | Conversa com o Consultor IA (Spring AI + Gemini), retornando `reply`, `budgetMutated` e `executedTools`. |

### Ferramentas (`FinancialTools` com `@Tool`) expostas ao Gemini
- `getBudgetSummary`: consulta o panorama consolidado e divisão 50/50 do mês.
- `updateExpense`: localiza uma conta por ID (`exp-3`) ou nome (`Luz`) e altera valor/centavos ou status pago no PostgreSQL.
- `createExpense`: registra nova despesa no caixa unificado ou na metade individual.
- `simulatePurchase`: executa o simulador "Posso Comprar?" sem gravar no banco.
- `simulateSalaryIncrease`: executa o simulador de aumento salarial futuro com plano `50/30/20`.

---

## 5. Como Executar Localmente

### Pré-requisitos
- **Java 21+** instalado
- **Docker** e **Docker Compose** ativos
- Uma chave de API do Google AI Studio (**Gemini API Key**) para usar a aba Consultor IA

### Passo 1 — Subir o PostgreSQL 16 (porta `5433`)

Na raiz do projeto, suba o container do banco com volume persistente:

```bash
docker compose up -d
```

> O PostgreSQL ficará disponível em `localhost:5433` (banco `finagent`, usuário/senha padrão de desenvolvimento `finagent`, sobrescritíveis via variáveis `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` e `DB_PASSWORD`). Na inicialização da aplicação, o **Flyway** criará automaticamente as tabelas e populará o cenário oficial `2026-11` (`11/26`).

### Passo 2 — Configurar a `GEMINI_API_KEY`

Exporte sua chave da API do Gemini no terminal (nunca grave chaves reais em arquivos versionados):

```bash
export GEMINI_API_KEY="sua_chave_do_google_ai_studio_aqui"
```

### Passo 3 — Iniciar o FinAgent

```bash
./mvnw spring-boot:run
```

Acesse no navegador ou celular (mesma rede Wi-Fi):
- **Aplicação Web / PWA:** http://localhost:8080 (login padrão dev: `vitor` / `finagent123`, configurável via `APP_USERNAME` e `APP_PASSWORD`)
- **Healthcheck Público:** http://localhost:8080/health
- **JSON do Orçamento 11/26:** http://localhost:8080/api/budget/2026-11

> **Dica PWA no celular:** Abra o endereço no Safari (iOS -> *Compartilhar > Adicionar à Tela de Início*) ou Chrome (Android -> *Instalar aplicativo*) para usar em tela cheia como app nativo.

---

## 6. Deploy Gratuito (Render + Neon PostgreSQL)

O projeto possui `Dockerfile` multi-stage otimizado para o plano gratuito do Render (`eclipse-temurin:21-jre-alpine` com `-Xmx384m`):

1. Crie um banco PostgreSQL gratuito no **Neon** e copie a string JDBC (`jdbc:postgresql://<host>/<db>?sslmode=require`).
2. No **Render**, crie um **Web Service** apontando para o repositório (Runtime: **Docker**, Health Check Path: `/health`).
3. Configure as variáveis de ambiente no Render:
   - `SPRING_DATASOURCE_URL` = URL JDBC do Neon
   - `SPRING_DATASOURCE_USERNAME` = Usuário do Neon
   - `SPRING_DATASOURCE_PASSWORD` = Senha do Neon
   - `APP_USERNAME` = Seu usuário de acesso ao painel
   - `APP_PASSWORD` = Sua senha forte de acesso ao painel
   - `GEMINI_API_KEY` = Sua chave do Google AI Studio

---

## 7. Executando os Testes Automatizados

Toda a suíte de testes unitários e de integração roda `100%` offline usando H2 em modo PostgreSQL + Flyway (`ddl-auto=validate`), sem depender de Docker ativo nem de chamadas externas à API do Gemini:

```bash
./mvnw test
```
