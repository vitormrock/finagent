
![Ilustração Casa em Dia](image.png)

# FinAgent (Casa em Dia) — Controle Financeiro Unificado + Consultor IA

Aplicação web responsiva (**PWA instalável**) construída em **Java 21 + Spring Boot 3.4 + Spring Security + Spring AI (Gemini) + PostgreSQL 16** para gestão financeira familiar unificada entre duas pessoas (**Usuário + Mãe / Família**), com contas **multi-família 100% isoladas e iniciadas do zero**, Termo de União obrigatório, divisão automática **50/50** da sobra livre mensal, histórico **Desfazer/Refazer** com **Lista Duplamente Encadeada**, cache inteligente da IA e **Tool Calling (`@Tool`)** real sobre o banco de dados.

---

## 1. Visão Geral e Regras de Negócio

O **FinAgent — Casa em Dia** resolve o controle mensal de um orçamento compartilhado onde entradas caem em dias distintos (28, 01 e 05) somadas ao Vale Alimentação (VA):

- **Multi-Família Zerado e Isolado + Moradores Dinâmicos (v0.7):** Cada conta cadastrada em `/register` começa `100%` zerada, permite cadastrar quantos moradores quiser (ex.: `"Vitor"`, `"Mãe Leda"`, `"Tia Carla"`, gerenciáveis em `/api/family/members`) e associa entradas e contas a um morador específico ou à opção compartilhada `"Da Casa"`.
- **Dois Modos de Divisão Escolhidos pela Família:**
  - **`Caixa Único` (`CAIXA_UNICO`):** Soma todas as entradas, paga todas as contas e divide o saldo livre igualmente entre os moradores.
  - **`Só Contas da Casa` (`SO_CONTAS_DA_CASA`):** Cada morador mantém suas próprias entradas, racha igualmente apenas as contas `"Da Casa"` e desconta da própria parte as contas marcadas com seu nome.
- **Tela Inicial Unificada + Vencimento + Cópia de Contas Fixas:** Seletor de Mês/Ano no topo, blocos lado a lado de `"Dinheiro que entra"` e `"Contas do mês"` (ordenadas pelo que vence primeiro via `dueDay`), botão `"Copiar contas fixas do mês passado"` (desmarcadas como não pagas) e aba dedicada **"Comparar Meses"**.
- **Lançamento Inteligente em Lote pela IA (`@Tool` + `@Transactional`):** Permite digitar várias entradas e contas de uma só vez no chat, salvando em transação única, registrando na Lista Duplamente Encadeada (`Undo/Redo`), invalidando o cache da IA e navegando automaticamente para a tela `"Nossa Casa"` (`navigateTo: "casa"`).
- **Termo de União Obrigatório:** No cadastro e no primeiro acesso, exibe a ilustração familiar e exige aceite explícito do compromisso: *"Organizar e construir algo com quem você ama é maravilhoso. Não faça disso uma briga, faça disso uma união."*
- **Identidade Visual "Casa em Dia":** Tema escuro acolhedor (`#14110F` fundo, `#1F1A17` cards, `#C96442` terracota, `#D9A04E` ocre, `#38A169` verde), linguagem simples em PT-BR para todas as idades, tela guiada para montar a casa do zero, autocomplete e atalhos rápidos de contas.
- **Desfazer e Refazer (Lista Duplamente Encadeada):** Histórico de sessão implementado com estrutura própria de **Lista Duplamente Encadeada** (`DoublyLinkedHistoryList` com ponteiros `prev` e `next`), permitindo desfazer (`POST /api/history/undo`) e refazer (`POST /api/history/redo`) lançamentos, edições e exclusões.
- **Precisão Monetária Estrita:** `100%` dos cálculos financeiros utilizam `java.math.BigDecimal` com escala `2` e `RoundingMode.HALF_UP` (zero `double` ou `float`).
- **Renda Unificada + Regra do Vale Alimentação (VA):** A renda total soma entradas em dinheiro + benefício VA. O VA cobre prioritariamente despesas da categoria `ALIMENTACAO`; somente o que exceder o VA é abatido do caixa em dinheiro.
- **Divisão Automática 50/50:** Após quitar as despesas do caixa unificado (`UNIFIED`), a sobra livre é dividida igualmente (`50%` para cada). Despesas lançadas com escopo individual (`USER_SHARE` ou `MOTHER_SHARE`) abatem apenas da metade correspondente, mantendo a outra metade intacta.
- **Modo Projeção Sem Parcelas:** Permite simular instantaneamente o alívio mensal excluindo parcelamentos marcados com `excludeInProjection = true` (ex.: Stela, Joia Tia Carla e Boticário = `+R$ 489,90/mês` livres, ou `+R$ 244,95` por pessoa).
- **Simuladores Integrados:**
  - **"Posso Comprar?"**: Avalia qualquer compra antes de passar o cartão com semáforo (`SAFE`, `CAUTION`, `DANGER`), percentual de comprometimento e saldo resultante.
  - **Simulador de Futuro**: Projeta aumentos salariais e sugere alocação inteligente **50 / 30 / 20** sobre o ganho extra mensal (`50%` Reserva de Emergência com projeção de 12 meses, `30%` Metas/Parcelas, `20%` Lazer).
- **Consultor Financeiro IA + Cache Automático (Spring AI + Gemini):** Agente conversacional em português conectado às ferramentas reais (`@Tool`) com cache por usuário (`AdvisorResponseCache`) invalidado automaticamente sempre que qualquer receita ou despesa daquela família sofre mutação.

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
| **Linguagem** | Java 21 (`record`, `sealed interface`, pattern matching `switch`, coleções imutáveis) |
| **Backend Framework** | Spring Boot `3.4.4` (Web, Security, Validation, Data JPA) |
| **Inteligência Artificial** | Spring AI `1.1.2` (`spring-ai-starter-model-google-genai` — Gemini API + `@Tool` + Cache LRU/TTL) |
| **Banco de Dados & Schema** | PostgreSQL `16` (`docker-compose.yml`) + Flyway (`V1`, `V2`, `V3`, `V4`) |
| **Frontend & Mobile** | HTML5 + CSS "Casa em Dia" + Vanilla JS + PWA (`manifest.json`, `sw.js`, ícones PNG/SVG) |
| **Testes Automatizados** | JUnit 5 + MockMvc + Spring Security Test + Mockito + H2 em modo PostgreSQL (`100%` offline) |
| **Build** | Maven Wrapper (`./mvnw`) + `Dockerfile` multi-stage |

---

## 4. Endpoints REST e Ferramentas da IA (`@Tool`)

### Contratos HTTP REST e Autenticação

| Método | Endpoint | Descrição |
| :--- | :--- | :--- |
| `GET/POST` | `/login` e `/register` | Autenticação por sessão e cadastro de nova família zerada com Termo de União obrigatório. |
| `GET/POST` | `/union-terms` | Exibição e aceite obrigatório do Termo de União no primeiro acesso. |
| `GET` | `/api/budget/{yearMonth}` | Retorna entradas, despesas ordenadas por vencimento, moradores, modo de divisão, resumo individual (`memberShares`), projeção e estado `history`. |
| `GET` | `/api/budget/comparison` | Compara todos os meses cadastrados da família (entradas, pagas/pendentes e evolução da sobra real). |
| `POST` | `/api/budget/{yearMonth}/copy-previous-fixed` | Copia as contas fixas do mês anterior desmarcadas como não pagas (`paid = false`). |
| `GET/POST/DELETE` | `/api/family` e `/api/family/members` | Consulta configurações da casa e adiciona/remove moradores dinamicamente. |
| `PATCH` | `/api/family/split-mode` | Alterna entre `CAIXA_UNICO` ("Caixa Único") e `SO_CONTAS_DA_CASA` ("Só Contas da Casa"). |
| `PATCH` | `/api/expenses/{id}` | Atualiza parcialmente valor em centavos (`amount`), status pago (`paid`) ou descrição. |
| `POST` | `/api/expenses` | Cria nova despesa escolhendo abatimento no caixa unificado (`UNIFIED`) ou metade individual (`USER_SHARE` / `MOTHER_SHARE`). |
| `DELETE` | `/api/expenses/{id}` | Remove uma despesa lançada e retorna o orçamento recalculado. |
| `PATCH` | `/api/incomes/{id}` | Atualiza valor efetivo ou status recebido (`received`) de uma entrada. |
| `POST` | `/api/incomes` | Cria uma nova entrada financeira no período. |
| `DELETE` | `/api/incomes/{id}` | Remove uma entrada financeira e recalcula o mês. |
| `POST` | `/api/history/undo` | Desfaz a última alteração da sessão do usuário na Lista Duplamente Encadeada. |
| `POST` | `/api/history/redo` | Refaz a alteração desfeita na Lista Duplamente Encadeada. |
| `POST` | `/api/simulate/purchase` | Simula o impacto de uma compra retornando semáforo (`SAFE`, `CAUTION`, `DANGER`) e saldos antes/depois. |
| `POST` | `/api/simulate/salary` | Simula aumento salarial futuro e calcula alocação `50/30/20` sobre a sobra extra. |
| `POST` | `/api/chat` | Conversa com o Consultor IA (Spring AI + Gemini), retornando `reply`, `budgetMutated`, `executedTools` e `cached`. |

### Ferramentas (`FinancialTools` com `@Tool`) expostas ao Gemini
- `registerBatchItems` (`@Transactional`): lança várias entradas e contas de uma só vez a partir de texto livre, reconhecendo moradores, `"Da Casa"` e vencimentos (`dueDay`), sinalizando `navigateTo: "casa"`.
- `getBudgetSummary`: consulta o panorama consolidado, moradores e divisão ativa do mês.
- `compareMonths`: consulta o comparativo de evolução entre todos os meses cadastrados.
- `updateExpense`: localiza uma conta por ID (`exp-3`) ou nome (`Luz`) e altera valor/centavos ou status pago no PostgreSQL.
- `createExpense`: registra nova despesa associada a um morador ou `"Da Casa"` com vencimento opcional.
- `simulatePurchase`: executa o simulador "Cabe no Bolso?" sem gravar no banco.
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
- **Aplicação Web / PWA:** http://localhost:8080
- **JSON do Orçamento 11/26:** http://localhost:8080/api/budget/2026-11

> **Dica PWA no celular:** Abra o endereço no Safari (iOS -> *Compartilhar > Adicionar à Tela de Início*) ou Chrome (Android -> *Instalar aplicativo*) para usar em tela cheia como app nativo.

---

## 6. Executando os Testes Automatizados

Toda a suíte de testes unitários e de integração roda `100%` offline usando H2 em modo PostgreSQL + Flyway (`ddl-auto=validate`), sem depender de Docker ativo nem de chamadas externas à API do Gemini:

```bash
./mvnw test
```




