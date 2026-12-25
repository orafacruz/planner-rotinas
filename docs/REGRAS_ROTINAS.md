# Regras de Elegibilidade, Meta Semanal, Streak e Bônus

Este documento descreve a regra oficial compartilhada entre o **Planner Web (`/docs/analytics.js`)** e o **Planner Android (`RoutineAnalytics.kt` / `PlannerViewModel.kt`)** — sem necessidade de alterar o esquema do Firestore.

## 1. Conceitos base
- **Dias elegíveis (`eligibleDays`):** conjunto de dias da semana (`1=Dom … 7=Sáb`, padrão `Calendar.DAY_OF_WEEK`) em que a rotina é esperada. Se vazio, assume todos os 7 dias.
- **Meta semanal efetiva (`effectiveWeeklyGoal`):**
  ```
  effectiveWeeklyGoal = clamp(weeklyGoal, min = 1, max = eligibleDays.size)
  ```
  Impede metas impossíveis (ex.: 5 dias por semana quando apenas Ter e Qui estão marcados).

## 2. Anel e contador “X/Y metas hoje” (Item 1)
Na tela inicial de categorias (Web), o anel de progresso e o resumo `X/Y metas hoje` consideram **apenas rotinas elegíveis na data de hoje**:
- Se houver rotinas elegíveis hoje: exibe `metCount/eligibleCount metas hoje` (e informa `· N folga` quando existir alguma em descanso).
- Se **nenhuma** rotina da categoria for elegível hoje: anel neutro (`0`) e texto `Descanso hoje · N em folga`.

## 3. Indicação visual de “Descanso hoje” e filtro (Item 2)
Na tela de detalhe da categoria (Web):
- Rotinas fora de `eligibleDays` para o dia exibido (`Hoje` ou `Ontem`) recebem estilo tracejado suave e badge **`Descanso hoje`** (ou **`Folga ontem`**).
- O stepper (`− 0 +`) permanece ativo para permitir registrar uma realização extra opcional (bônus).
- Um seletor **`Todas` / `Só do dia`** permite focar apenas nas rotinas agendadas para aquele dia.

## 4. Formulário inteligente da rotina (Item 3)
No modal de criação/edição de rotina (Web):
- **Atalhos rápidos:** `Todos`, `Seg–Sex` e `Fim de semana`.
- **Limite dinâmico:** o `max` da meta semanal acompanha automaticamente a quantidade de dias selecionados e ajusta o valor para baixo se necessário.
- **Resumo em tempo real:** explica exatamente se a configuração gera **Streak diário (`🔥 d`)** ou **Streak semanal (`🔥 sem`)**, e como dias de folga se comportam para **Hábito** vs. **Evitar**.

## 5. Streak inteligente: Diário vs. Semanal (Item 4)
O modo é decidido automaticamente sem novos campos no banco:

| Configuração | Modo | Unidade | Tolerância |
| --- | --- | --- | --- |
| `effectiveWeeklyGoal >= eligibleDays.size` | **Diário (fixo)** | `🔥 Nd` | Hoje ainda aberto para hábitos não quebra o streak |
| `effectiveWeeklyGoal < eligibleDays.size` | **Semanal (flexível)** | `🔥 N sem` | Semana atual em andamento abaixo da meta não quebra o streak |

- Semanas são sempre **segunda a domingo**.
- Dias **não elegíveis** nunca quebram streak diário.
- A mesma regra e os mesmos badges (`d` / `sem`) funcionam no Web, no Android (`StreakPill`, `BestStreakPill`, `RoutineCardItem`, `InsightsDashboard`) e na exportação em PDF do Android.

## 6. Dias extras como bônus — e trava de segurança (Item 5)
No progresso semanal (`Semana X/Y`) e no streak semanal:
- **Hábitos (`negative = false`):** cumprir a meta diária num dia fora de `eligibleDays` conta como **`bonusDays`**, somando em `daysDone = eligibleDone + bonusDays`. Na interface aparece `Semana 3/3 (+1 bônus)`.
- **Limites a evitar (`negative = true`):** dias de folga **nunca** geram bônus (`bonusDays = 0`). Isso evita que deixar `count = 0` num dia não elegível some pontos grátis sem esforço.
- **Não penalização:** deixar `count = 0` em um dia não elegível **nunca** reduz `Semana X/Y`, taxa de período (`7d/14d/30d/90d`), ranking de categorias ou mapa de calor.

## 7. Novos ícones de categoria
Adicionados em paridade no Android (`RoutineCategoryStyle.kt`) e no Web (`docs/app.js`):
- `games` — **Lazer** (`Icons.Default.SportsEsports` / 🎮)
- `dice` — **Jogos** (`Icons.Default.Casino` / 🎲)

## 8. Mapa de arquivos
- **Web:** `docs/analytics.js`, `docs/app.js`, `docs/styles.css`, `docs/sw.js` (`v7`), `docs/analytics.test.mjs`
- **Android:** `RoutineAnalytics.kt`, `PlannerViewModel.kt`, `RoutineInsightsComponents.kt`, `InsightsDashboard.kt`, `RoutinesView.kt`, `RoutineCategoryStyle.kt`, `RoutineAnalyticsTest.kt`
