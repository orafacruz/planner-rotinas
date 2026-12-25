# Testes e Revisão — Regras de Rotinas (Web & Android)

Registro dos testes automatizados executados e da revisão técnica realizada após a implementação dos itens **1 a 5** de elegibilidade de dias da semana, meta semanal, streak inteligente, dias bônus e dos novos ícones **Lazer (`games`)** e **Jogos (`dice`)**.

## 1. Como executar os testes

### Web (Node.js)
```bash
node --test docs/analytics.test.mjs
node --input-type=module --check < docs/app.js
node --input-type=module --check < docs/firebase-sync.js
node --check docs/sw.js
```

### Android (JUnit)
```bash
./gradlew :app:testDebugUnitTest --console=plain
```

## 2. Matriz de testes e resultados

### Suíte Web (`docs/analytics.test.mjs`) — **8/8 aprovados**
| # | Cenário testado | Item | Resultado |
| --- | --- | --- | --- |
| 1 | `isRoutineDaySuccessful` para hábitos e limites (`evitar`) | Base | PASS |
| 2 | `getEffectiveWeeklyGoal` limita `weeklyGoal` ao total de `eligibleDays` (inclusive `0` e lista vazia) | Item 3 | PASS |
| 3 | `computeCategoryTodaySummary` conta apenas rotinas elegíveis hoje e trata categoria 100% em folga (`ratio = 0`) | Item 1 | PASS |
| 4 | `isRoutineEligibleOnDate` diferencia dia ativo (sexta) vs. descanso (sábado/domingo) | Item 2 | PASS |
| 5 | `computeRoutineStreaks` usa modo **diário** quando `weeklyGoal >= eligibleDays` e mantém tolerância matinal | Item 4 | PASS |
| 6 | `computeRoutineStreaks` usa modo **semanal** quando `weeklyGoal < eligibleDays`, soma bônus de sábado e mantém tolerância na semana em andamento | Itens 4 e 5 | PASS |
| 7 | `computeWeeklyProgress` concede `bonusDays` **apenas para hábitos**, nunca para rotinas `evitar` | Item 5 | PASS |
| 8 | `computePeriodRate` e `computeMonthlyHeatmap` ignoram dias não elegíveis no denominador | Base | PASS |

- Verificação de sintaxe JS (`docs/app.js`, `docs/firebase-sync.js`, `docs/sw.js`): **WEB_ALL_OK**

### Suíte Android (`app/src/test/java/com/example/RoutineAnalyticsTest.kt`) — **BUILD SUCCESSFUL**
- `isRoutineDaySuccessful_respectsHabitsAndAvoidance` — **PASS**
- `computeRoutineStreaks_handlesEligibleDaysMorningToleranceAndAvoidance` — **PASS**
- `computeCategoryRankings_ordersByCompletionRateThenStreak` — **PASS**
- `computeMonthlyHeatmap_marksRatiosFutureAndComments` — **PASS**
- `getEffectiveWeeklyGoal_clampsToEligibleDaysCount` — **PASS**
- `computeWeeklyProgress_grantsBonusOffDaysOnlyToHabits` — **PASS**
- `computeRoutineStreaks_usesWeeklyModeWithGraceWeekForFlexibleRoutines` — **PASS**

### Compilação Android (`compile_applet`)
- **Build succeeded - the applet is compiled**

## 3. Revisão técnica (pontos confirmados e cuidados futuros)
- **Compatibilidade total com Firestore:** nenhum campo novo foi exigido; tudo é derivado de `eligibleDays` e `weeklyGoal`, preservando rotinas já salvas na nuvem.
- **Proteção contra falsos bônus:** rotinas do tipo `evitar` (`negative = true`) **nunca** recebem `bonusDays` em dias de folga, evitando pontuação gratuita quando `count = 0`.
- **Paridade Web ↔ Android:** a matemática de `computeWeeklyProgress`, `getEffectiveWeeklyGoal`, `computeRoutineStreaks` (diário vs. semanal com tolerância), ícones `games` (Lazer) / `dice` (Jogos) e sufixos `d` / `sem` está idêntica nas duas plataformas.
- **Cache PWA atualizado:** `docs/sw.js` incrementado para `planner-web-shell-v7` (estratégia *network-first*).
- **Observação de UX futura (Android):** o modal de rotina e o filtro `Só do dia / Todas` com selo `Descanso hoje` já estão ativos na versão Web; se desejar, podem ser espelhados no formulário/lista do Android em uma próxima etapa.
