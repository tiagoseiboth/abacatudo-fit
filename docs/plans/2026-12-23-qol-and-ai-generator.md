# Abacatudo Fit — Plano de Implementação de QoL e Gerador Inteligente de Fichas

> **Referência de design:** [qol-and-ai-generator-design.md](../qol-and-ai-generator-design.md)  
> **Base atual:** Android `v1.8.0` (build 12) + PWA iOS `1.8.0` (`https://abacatudo-fit.abacatudo.workers.dev`)  
> **Objetivo:** Implementar em paridade no **Android nativo** e na **PWA para iOS** as 4 frentes de QoL (Treino Ativo, Fichas/Rotina, Paridade PWA ↔ Android, Catálogo/Evolução) e o **Gerador Inteligente de Fichas** (endpoint `/api/ai/generate-workout` no Worker Cloudflare `abacatudo-fit` + motor determinístico offline ativo imediatamente até que `GEMINI_API_KEY` seja configurado).

---

## Arquitetura, Stack e Convenções

- **Arquitetura (Opção A):**
  - Backup em nuvem **retrocompatível (`schemaVersion: 1` preservado)** com campos opcionais e defaults.
  - Módulos de domínio espelhados em Kotlin (Android) e TypeScript (PWA).
  - Worker Cloudflare unificado (`pwa/worker/index.ts`) com `runWorkerFirst: ["/api/*"]`, mantendo assets estáticos servidos direto da borda.
  - Motor determinístico offline (`OfflineWorkoutGenerator`) ativo desde já em `503 AI_NOT_CONFIGURED`, erro/cota ou offline.
- **Tech Stack:**
  - Android: Kotlin, Jetpack Compose, Room (`v1 → v2`), DataStore, JUnit.
  - PWA: React 19, TypeScript 5, Vite 6, `vite-plugin-pwa`, Dexie (`v1 → v2`), Vitest, Playwright (`390×844`).
  - Cloudflare: `cf` CLI `v1.3.0`, `cloudflare.config.ts` (`@cloudflare/config/public`).
- **Windows PowerShell 5.1:** encadear comandos com `;` (não usar `&&`), usar `npm.cmd`, `npx.cmd` e `.\gradlew.bat`.

---

## Contratos Verificados e Pontos de Atenção

1. **Novos campos opcionais retrocompatíveis (`schemaVersion: 1`):**
   - `BackupExerciseDto`: `isFavorite: Int = 0` (`boolean` no domínio local).
   - `BackupPreferencesDto`: `keepScreenOnDuringWorkout: Boolean = true`, `quickWeightStepKg: Double = 2.5`.
2. **Migração Android Room (`FitDatabase.kt`):**
   - Subir `version = 1` → `version = 2`, registrar `.addMigrations(MIGRATION_1_2)` executando:
     `ALTER TABLE exercises ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0`.
3. **Migração PWA Dexie (`pwa/src/data/db.ts`):**
   - Declarar `this.version(2)` adicionando o índice `isFavorite` em `exercises` e `.upgrade()` preenchendo `isFavorite = false` nos registros antigos sem tocar em treinos, fichas, medidas ou fotos.
4. **Reaproveitamento no Android (não duplicar):**
   - `WorkoutCalculators.kt` **já implementa** `computeLastReferenceForExercise`, `computeExercisePrs`, `computeExerciseProgressSeries`, `computeProgressionSuggestion`, `computeBarbellPlates` e `computeConsistencySummary`.
   - O Android adiciona apenas os **novos** calculadores (`QolCalculators.kt` e `OfflineWorkoutGenerator.kt`); a PWA porta os existentes e implementa os mesmos novos.
5. **Cloudflare Worker (`cf` v1.3.0):**
   - `AssetsSchema` em `@cloudflare/config` suporta `notFoundHandling: 'single-page-application'` e `runWorkerFirst: ['/api/*']`.
   - Ao configurar `entrypoint` em `cloudflare.config.ts`, **não** usar `cf deploy ./dist` (proibido quando há entrypoint); ajustar o script `deploy` para rodar `npm run sync-assets` + build + `cf deploy` (validado com `cf deploy --dry-run`).
   - Habilitar `observability: { enabled: true, logs: { enabled: true }, traces: { enabled: true, headSamplingRate: 0.05 }, issues: { enabled: true } }`.
   - Nunca commitar `GEMINI_API_KEY` ou `.dev.vars*`. Sem o secret, o Worker responde HTTP `503` `{ error: "AI_NOT_CONFIGURED", fallback: "offline" }`.

---

## Marco 1 — Dados, Domínio Compartilhado e PWA iOS (Paridade + QoL)

### Task 1 — Schema Retrocompatível (PWA Dexie v2 + Backup Contract) & Módulos de Domínio PWA (TDD)

**Arquivos:**
- Modificar: `pwa/src/domain/models.ts`
- Modificar: `pwa/src/data/db.ts`
- Modificar: `pwa/src/data/seedCatalog.ts`
- Modificar: `pwa/src/data/remote/backupContract.ts`
- Modificar: `pwa/src/data/remote/backupContract.test.ts`
- Criar: `pwa/src/domain/qolCalculators.ts`
- Criar: `pwa/src/domain/qolCalculators.test.ts`
- Criar: `pwa/src/domain/offlineWorkoutGenerator.ts`
- Criar: `pwa/src/domain/offlineWorkoutGenerator.test.ts`
- Criar: `pwa/src/domain/wakeLock.ts`

**O que implementar:**
1. Adicionar `isFavorite: boolean` em `ExerciseRecord` (padrão `false`), `keepScreenOnDuringWorkout: boolean` (padrão `true`) e `quickWeightStepKg: number` (padrão `2.5`) em `AppPreferencesRecord` / `DEFAULT_PREFERENCES`.
2. Atualizar `AbacatudoFitDb` para `version(2)` com índice `isFavorite` e `.upgrade()`, preservando todos os dados da `v1`.
3. Atualizar `seedCatalog.ts` para preservar `isFavorite` ao atualizar metadados de catálogo.
4. Atualizar `backupContract.ts` com defaults opcionais e adicionar teste garantindo leitura limpa de JSON `v1.8.0` sem os novos campos.
5. Implementar em `qolCalculators.ts` (espelhando `WorkoutCalculators.kt` + novos QoLs):
   - `computeBarbellPlates(targetWeightKg, barWeightKg)`
   - `computeLastReference(sessions, sessionExercises, sessionSets, exerciseId)`
   - `computeProgressionSuggestion(sessions, sessionExercises, sessionSets, exerciseId, trackingType, targetRepsLabel)`
   - `generateWarmupSets(workingWeightKg, stepKg)` (`40% × 10`, `60% × 6`, `80% × 3`, arredondado ao passo)
   - `detectLivePr(sessionExercises, sessionSets, currentSet, exerciseId)` (compara maior carga e 1RM Epley contra histórico anterior)
   - `rankSwapCandidates(exercises, currentExercise)` (mesmo `primaryMuscle` primeiro, depois favoritos, depois equipamento diferente)
   - `computeWeeklyRoutineSummary(templates, sessions, weeklyGoal, today)` (`workoutsThisWeek`, `weekDaysMap`, `currentWeekStreak`, `suggestedNextTemplate`)
   - `computeWeeklyMuscleVolume(sessions, sessionExercises, sessionSets, today)` (últimos 7 dias por `MuscleGroup`)
   - `computeExerciseProgressSeries(sessions, sessionExercises, sessionSets, exerciseId)`
6. Implementar `offlineWorkoutGenerator.ts` gerando divisões balanceadas (`Full Body`, `Upper/Lower`, `PPL`, `Upper/Lower/PPL`) conforme objetivo, nível, dias (`2–6`), duração (`30/45/60/75 min`), equipamentos e foco opcional, garantindo **100% de slugs reais de `CATALOG_SEED`**.
7. Implementar `wakeLock.ts` (`acquireScreenWakeLock` / `releaseScreenWakeLock` com reaquisição em `visibilitychange` e fallback silencioso).
8. Escrever testes TDD em `qolCalculators.test.ts`, `offlineWorkoutGenerator.test.ts` e `backupContract.test.ts`.

**Verificação:**
```powershell
Set-Location "E:\projetos\abacatudo-fit\pwa"; npx.cmd vitest run src/domain/ src/data/
```
**Esperado:** 100% dos testes de domínio, seed, migração retrocompatível e gerador offline passam.

---

### Task 2 — PWA Paridade & QoL no Treino Ativo

**Arquivos:**
- Criar: `pwa/src/features/ativo/PlateCalculatorModal.tsx`
- Criar: `pwa/src/features/ativo/SwapExerciseModal.tsx`
- Modificar: `pwa/src/features/ativo/ActiveWorkoutOverlay.tsx`
- Modificar: `pwa/src/features/ativo/FinishWorkoutModal.tsx`
- Modificar: `pwa/src/App.tsx`

**O que implementar:**
1. Barra superior de progresso do treino (`X/Y séries concluídas` + volume total ao vivo).
2. Por exercício:
   - Chip `Última: 80kg × 10` + chip de **Sugestão de progressão** com botão *Aplicar*.
   - Botão **Anilhas** abrindo `PlateCalculatorModal` (prévia visual simétrica da barra + anilhas por lado).
   - Botão **Trocar** abrindo `SwapExerciseModal` (ordenado por `rankSwapCandidates`, preservando séries/descanso, toggle manter/limpar cargas).
   - Botão **+ Aquecimento** inserindo séries `Aq` (`generateWarmupSets`) antes da 1ª série válida.
   - Botão **+ Bi-set** para vincular o exercício ao anterior/próximo.
   - Toque no chip `Descanso Xs` abrindo presets rápidos (`30 / 60 / 90 / 120 / 150 / 180 s`).
3. Por série:
   - Botões compactos `-step` / `+step` usando `prefs.quickWeightStepKg` + atalho *Copiar carga para próximas*.
   - Selo dourado **`PR!`** e toast sutil ao concluir série que bate recorde (`detectLivePr`).
   - Cronômetro inline (Iniciar/Pausar/Aplicar) em séries de tempo/isometria (`duration_only` / `duration_distance`).
4. **Desfazer (Undo) 5s:** remover série ou exercício mantém toast com ação *Desfazer* antes de confirmar exclusão definitiva.
5. **Wake Lock:** ativar `wakeLock.ts` enquanto houver treino ativo aberto e `prefs.keepScreenOnDuringWorkout === true`.
6. **`FinishWorkoutModal`:** se o treino nasceu de uma ficha e houve diferença estrutural (exercícios ou contagem de séries), exibir checkbox opcional *"Atualizar ficha com essas alterações"* (desmarcado por padrão).

**Verificação:**
```powershell
Set-Location "E:\projetos\abacatudo-fit\pwa"; npx.cmd tsc --noEmit
```
**Esperado:** saída `0` sem erros de tipo.

---

### Task 3 — PWA Gestão de Fichas, Favoritos, Evolução Semanal, Perfil & Wizard Gerador

**Arquivos:**
- Criar: `pwa/src/data/remote/aiWorkoutClient.ts`
- Criar: `pwa/src/features/treinar/AiWorkoutWizardModal.tsx`
- Criar: `pwa/src/features/evolucao/ExerciseProgressModal.tsx`
- Modificar: `pwa/src/features/treinar/TreinarTab.tsx`
- Modificar: `pwa/src/features/exercicios/ExerciciosTab.tsx`
- Modificar: `pwa/src/features/exercicios/ExerciseDetailModal.tsx`
- Modificar: `pwa/src/features/evolucao/EvolucaoTab.tsx`
- Modificar: `pwa/src/features/evolucao/SessionHistoryView.tsx`
- Modificar: `pwa/src/features/perfil/PerfilTab.tsx`

**O que implementar:**
1. **`TreinarTab`:** card de resumo semanal no topo (`X/N dias`, bolinhas Seg–Dom, *streak* semanal e próximo treino sugerido com botão *Iniciar agora*), botão **Duplicar** em cada ficha e botão **Gerar ficha inteligente**.
2. **`aiWorkoutClient.ts` + `AiWorkoutWizardModal.tsx`:** wizard (objetivo, nível, dias `2–6`, duração, equipamento, foco opcional) que chama `POST /api/ai/generate-workout` com JWT Supabase (*timeout* `12 s`) e cai automaticamente em `generateOfflineWorkoutPlan` (com aviso *"Gerado no modo offline inteligente"*); prévia editável permitindo remover/trocar exercícios antes de salvar.
3. **`ExerciciosTab` + `ExerciseDetailModal`:** estrela `isFavorite` + chip de filtro **Favoritos** (também nos seletores de adicionar/trocar exercício).
4. **`EvolucaoTab` + `SessionHistoryView` + `ExerciseProgressModal`:** seção **Músculos na semana** (barras horizontais dos últimos 7 dias por `MuscleGroup`) e abertura de gráfico SVG de carga máxima/1RM + últimas 10 execuções ao tocar em um PR.
5. **`PerfilTab`:** switch *Manter tela acesa no treino* (`keepScreenOnDuringWorkout`) e chips *Passo rápido de carga* (`1 / 2 / 2,5 / 5 kg`).

**Verificação:**
```powershell
Set-Location "E:\projetos\abacatudo-fit\pwa"; npx.cmd tsc --noEmit; npm.cmd test
```
**Esperado:** `tsc` com saída `0` e todos os testes Vitest verdes.

---

## Marco 2 — Android Nativo (Room v2, Domínio QoL, UI Compose & Gerador de Fichas)

### Task 4 — Android Room Migration 1→2, Preferences & Backup DTO Retrocompatível (TDD)

**Arquivos:**
- Modificar: `app/src/main/kotlin/com/abacatudo/fit/data/local/FitEntities.kt`
- Modificar: `app/src/main/kotlin/com/abacatudo/fit/data/local/FitDatabase.kt`
- Modificar: `app/src/main/kotlin/com/abacatudo/fit/data/local/FitDaos.kt`
- Modificar: `app/src/main/kotlin/com/abacatudo/fit/data/local/FitSettingsDataStore.kt`
- Modificar: `app/src/main/kotlin/com/abacatudo/fit/domain/model/FitModels.kt`
- Modificar: `app/src/main/kotlin/com/abacatudo/fit/data/transfer/BackupPayloadModels.kt`
- Modificar: `app/src/main/kotlin/com/abacatudo/fit/data/repository/FitRepository.kt`
- Criar: `app/src/test/kotlin/com/abacatudo/fit/BackupRetrocompatTest.kt`

**O que implementar:**
1. Adicionar `val isFavorite: Int = 0` em `ExerciseEntity`, `val isFavorite: Boolean = false` em `Exercise`, migração `MIGRATION_1_2` em `FitDatabase` (`version = 2`), método `setExerciseFavorite(exerciseId, isFavorite)` no DAO e no repositório.
2. Adicionar `keepScreenOnDuringWorkout: Boolean = true` e `quickWeightStepKg: Double = 2.5` em `FitPreferences` / `FitSettingsDataStore` e `restoreBackupPreferences`.
3. Adicionar campos opcionais com default em `BackupExerciseDto` (`isFavorite: Int = 0`) e `BackupPreferencesDto` (`keepScreenOnDuringWorkout: Boolean = true`, `quickWeightStepKg: Double = 2.5`).
4. Criar `BackupRetrocompatTest.kt` validando decodificação de payload `v1.8.0` sem os novos campos e round-trip completo com os novos campos.

**Verificação:**
```powershell
Set-Location "E:\projetos\abacatudo-fit"; .\gradlew.bat :app:testDebugUnitTest --tests "*BackupRetrocompatTest*"
```
**Esperado:** teste de retrocompatibilidade verde.

---

### Task 5 — Android Novos Calculadores QoL & Motor Offline de Fichas (TDD)

**Arquivos:**
- Criar: `app/src/main/kotlin/com/abacatudo/fit/domain/calc/QolCalculators.kt`
- Criar: `app/src/main/kotlin/com/abacatudo/fit/domain/calc/OfflineWorkoutGenerator.kt`
- Criar: `app/src/main/kotlin/com/abacatudo/fit/data/remote/AiWorkoutClient.kt`
- Criar: `app/src/test/kotlin/com/abacatudo/fit/QolCalculatorsTest.kt`
- Criar: `app/src/test/kotlin/com/abacatudo/fit/OfflineWorkoutGeneratorTest.kt`

**O que implementar:**
1. Espelhar exatamente a lógica da Task 1 em Kotlin (`generateWarmupSets`, `detectLivePr`, `rankSwapCandidates`, `computeNextSuggestedTemplate`, `computeWeeklyMuscleVolume`).
2. Implementar `OfflineWorkoutGenerator` sobre `ExerciseCatalogSeed.all` garantindo 100% de slugs válidos e divisão balanceada.
3. Implementar `AiWorkoutClient` chamando `https://abacatudo-fit.abacatudo.workers.dev/api/ai/generate-workout` com JWT Supabase (*timeout* `12 s`) e fallback automático para `OfflineWorkoutGenerator`.
4. Escrever `QolCalculatorsTest.kt` e `OfflineWorkoutGeneratorTest.kt`.

**Verificação:**
```powershell
Set-Location "E:\projetos\abacatudo-fit"; .\gradlew.bat :app:testDebugUnitTest
```
**Esperado:** todos os testes unitários Android verdes.

---

### Task 6 — Android QoL no Treino Ativo (`ActiveWorkoutScreen` + `FinishCheckinScreen`)

**Arquivos:**
- Criar: `app/src/main/kotlin/com/abacatudo/fit/ui/components/SwapExerciseDialog.kt`
- Modificar: `app/src/main/kotlin/com/abacatudo/fit/ui/screens/ativo/ActiveWorkoutViewModel.kt`
- Modificar: `app/src/main/kotlin/com/abacatudo/fit/ui/screens/ativo/ActiveWorkoutScreen.kt`
- Modificar: `app/src/main/kotlin/com/abacatudo/fit/ui/screens/ativo/FinishCheckinScreen.kt`

**O que implementar:**
1. `SwapExerciseDialog` com filtro por favoritos, afinidade muscular e opção manter/limpar cargas.
2. Botão **+ Aquecimento** inserindo séries `Aq` (`40% / 60% / 80%`).
3. Ajuste rápido `-step / +step` usando `quickWeightStepKg` + atalho *Copiar carga para próximas*.
4. Selo dourado **`PR!`** ao vivo e toast sutil.
5. Edição rápida do tempo de descanso por exercício via presets (`30–180s`).
6. Snackbar *Desfazer* (`5 s`) ao excluir série ou exercício.
7. `DisposableEffect` controlando `WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON` conforme `keepScreenOnDuringWorkout`.
8. Checkbox opcional *"Atualizar ficha com essas alterações"* em `FinishCheckinScreen` quando houver divergência estrutural da ficha de origem.

**Verificação:**
```powershell
Set-Location "E:\projetos\abacatudo-fit"; .\gradlew.bat :app:compileDebugKotlin
```
**Esperado:** compilação limpa sem erros.

---

### Task 7 — Android Fichas, Favoritos, Evolução Semanal, Perfil & Wizard Gerador

**Arquivos:**
- Criar: `app/src/main/kotlin/com/abacatudo/fit/ui/screens/treinar/AiWorkoutWizardDialog.kt`
- Modificar: `app/src/main/kotlin/com/abacatudo/fit/ui/screens/treinar/TreinarScreen.kt`
- Modificar: `app/src/main/kotlin/com/abacatudo/fit/ui/screens/exercicios/ExerciciosScreen.kt`
- Modificar: `app/src/main/kotlin/com/abacatudo/fit/ui/screens/exercicios/ExerciseDetailScreen.kt`
- Modificar: `app/src/main/kotlin/com/abacatudo/fit/ui/screens/evolucao/EvolucaoScreen.kt`
- Modificar: `app/src/main/kotlin/com/abacatudo/fit/ui/screens/perfil/PerfilScreen.kt`

**O que implementar:**
1. Card de resumo semanal + *streak* + próximo treino sugerido (`Iniciar agora`), ação **Duplicar ficha** e botão **Gerar ficha inteligente** em `TreinarScreen`.
2. `AiWorkoutWizardDialog` com prévia editável e aviso transparente quando gerado em modo offline.
3. Estrela `isFavorite` e filtro **Favoritos** em `ExerciciosScreen` / `ExerciseDetailScreen`.
4. Card **Músculos na semana** e diálogo de evolução (carga máxima + 1RM + últimas 10 execuções) em `EvolucaoScreen`.
5. Switch *Manter tela acesa no treino* e chips *Passo rápido de carga* (`1 / 2 / 2,5 / 5 kg`) em `PerfilScreen`.

**Verificação:**
```powershell
Set-Location "E:\projetos\abacatudo-fit"; .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```
**Esperado:** testes unitários e APK debug gerados com `BUILD SUCCESSFUL`.

---

## Marco 3 — Cloudflare Worker `/api/ai/generate-workout`, Deploy & Verificação Ponta a Ponta

### Task 8 — Worker Cloudflare `/api/ai/generate-workout` (TDD)

**Arquivos:**
- Criar: `pwa/worker/index.ts`
- Criar: `pwa/worker/index.test.ts`
- Modificar: `pwa/cloudflare.config.ts`
- Modificar: `pwa/vite.config.ts` (se necessário para build de Worker + assets via `cf`)
- Modificar: `pwa/package.json`

**O que implementar:**
1. `pwa/worker/index.ts`:
   - Requisições fora de `/api/*` → `env.ASSETS.fetch(request)`.
   - `OPTIONS /api/ai/generate-workout` → headers CORS.
   - `POST /api/ai/generate-workout`:
     - Sem token / token inválido no Supabase `/auth/v1/user` → `401`.
     - Sem `env.GEMINI_API_KEY` → `503 { error: "AI_NOT_CONFIGURED", fallback: "offline" }`.
     - *Rate limit* simples por usuário/dia (`10/dia` em `Map` por isolate) → `429`.
     - Com `env.GEMINI_API_KEY`: chama Gemini `generateContent` com `responseSchema` estrito, valida/substitui qualquer `slug` alucinado pelo exercício válido mais próximo do mesmo `primaryMuscle` usando o catálogo empacotado.
2. Atualizar `pwa/cloudflare.config.ts` com `entrypoint`, `compatibilityDate: '2026-12-23'`, `compatibilityFlags: ['nodejs_compat']`, `env: { ASSETS: bindings.assets() }`, `assets: { notFoundHandling: 'single-page-application', runWorkerFirst: ['/api/*'] }` e `observability` (`logs: true`, `traces: 0.05`, `issues: true`).
3. Escrever `pwa/worker/index.test.ts` cobrindo: delegação de assets estáticos, `OPTIONS` CORS, `401` sem JWT, `503 AI_NOT_CONFIGURED` sem chave, `429` acima de 10/dia e sanitização de slug alucinado com mock da Gemini API.
4. Ajustar scripts de `deploy`/`deploy:dry-run` em `pwa/package.json` compatíveis com `cf` v1.3.0 quando há `entrypoint`.

**Verificação:**
```powershell
Set-Location "E:\projetos\abacatudo-fit\pwa"; npx.cmd vitest run worker/index.test.ts; npx.cmd cf deploy --dry-run
```
**Esperado:** todos os testes do Worker passam e `cf deploy --dry-run` encerra com `0`.

---

### Task 9 — Suíte E2E Playwright (PWA iOS `390×844`) cobrindo QoLs + Gerador Offline

**Arquivos:**
- Modificar: `pwa/e2e/pwa-ios.spec.ts`

**O que implementar:**
Cobrir no viewport `390×844`:
1. Resumo semanal + duplicar ficha.
2. Wizard `Gerar ficha inteligente` recebendo mock `503 AI_NOT_CONFIGURED`, caindo automaticamente no motor offline e salvando as fichas geradas.
3. Favoritar exercício + filtro **Favoritos**.
4. Treino ativo: **Trocar** exercício, **+ Aquecimento**, **Calculadora de anilhas**, ajuste `-step/+step`, selo **`PR!`**, exclusão com **Desfazer**, e opção *"Atualizar ficha"* ao concluir.
5. Aba Evolução: **Músculos na semana** + abertura do modal de evolução por exercício.

**Verificação:**
```powershell
Set-Location "E:\projetos\abacatudo-fit\pwa"; $env:PW_CHANNEL='chrome'; npx.cmd playwright test --reporter=list
```
**Esperado:** todos os testes E2E passam com `0` erros de console/página.

---

### Task 10 — Verificação Final Consolidada e Deploy Cloudflare

**Comandos finais:**
```powershell
Set-Location "E:\projetos\abacatudo-fit"; .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```
```powershell
Set-Location "E:\projetos\abacatudo-fit\pwa"; npx.cmd tsc --noEmit; npm.cmd test; npm.cmd run build; $env:PW_CHANNEL='chrome'; npx.cmd playwright test --reporter=list
```
```powershell
Set-Location "E:\projetos\abacatudo-fit\pwa"; npm.cmd run deploy
```

**Validação ao vivo após deploy:**
- `GET https://abacatudo-fit.abacatudo.workers.dev/` → HTTP `200`, `X-Frame-Options: SAMEORIGIN`.
- `POST https://abacatudo-fit.abacatudo.workers.dev/api/ai/generate-workout` sem header `Authorization` → HTTP `401`.
- Confirmar `git -C "E:\projetos\abacatudo-fit" status -s` sem artefatos ignorados ou segredos.
