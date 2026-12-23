# Abacatudo Fit — Design de QoL e Gerador Inteligente de Fichas (Android + PWA iOS)

> **Data:** 2026-12-23  
> **Base atual:** Android `v1.8.0` (build 12) + PWA iOS `1.8.0` (`https://abacatudo-fit.abacatudo.workers.dev`)  
> **Status:** Design validado (brainstorming concluído — pronto para planejamento de implementação)

---

## 1. Resumo do Entendimento

- **O que será construído:** um pacote completo de melhorias de **QoL (Qualidade de Vida)** e um **Gerador Inteligente de Fichas** em paridade entre o **app Android nativo** e a **PWA para iOS**, cobrindo 5 frentes:
  1. **Agilidade no Treino Ativo:** troca rápida de exercício (aparelho ocupado), gerador de séries de aquecimento em 1 toque, ajuste rápido de carga (`-step / +step`) e cópia para próximas séries, indicador de **PR ao vivo**, **Manter tela acesa** durante o treino, edição rápida do descanso por exercício e **Desfazer (Undo)** ao remover série/exercício.
  2. **Gestão Inteligente de Fichas e Rotina:** resumo semanal na aba **Treinar** (meta semanal, *streak* e sugestão do próximo treino na rotação), botão **Duplicar ficha** e opção de **atualizar a ficha original** ao concluir o treino.
  3. **Paridade PWA ↔ Android:** levar para a PWA os recursos que o Android já possui no treino ativo — **calculadora de anilhas**, referência da **última carga**, **sugestão de progressão**, barra de progresso de séries + volume total ao vivo, cronômetro inline em séries de tempo/isometria e atalho **+ Bi-set**.
  4. **Catálogo e Evolução mais práticos:** **favoritar exercícios** (com filtro rápido nos 121 exercícios), resumo de **músculos treinados na semana** e gráfico rápido de evolução de carga/1RM por exercício.
  5. **Gerador Automático de Fichas (IA + Fallback Offline):** wizard curto usando **exclusivamente slugs reais dos 121 exercícios do catálogo** (preservando visualização 3D), com endpoint seguro `POST /api/ai/generate-workout` no Worker Cloudflare `abacatudo-fit` e **motor determinístico offline ativo imediatamente** enquanto `GEMINI_API_KEY` não estiver configurada.
- **Por que existe:** reduzir toques e atrito no meio do treino na academia, eliminar diferenças de conveniência entre Android e iPhone e acelerar a montagem de divisões coerentes.
- **Para quem é:** usuários do Abacatudo Fit no Android e no iPhone (incluindo quem alterna entre aparelhos usando o mesmo backup na nuvem).
- **Restrições-chave:**
  - Nenhuma chave de API do Gemini embutida no APK Android ou no bundle da PWA.
  - Experiência offline-first preservada na academia (todo o QoL e o motor offline de fichas funcionam sem internet).
  - Retrocompatibilidade total com backups existentes (`v1.8.0`) e zero impacto no banco compartilhado com o Abacatudo Receitas.
- **Não-objetivos explícitos (fora deste ciclo):**
  - Integração com Health Connect, Apple Health ou *wearables*.
  - Chat aberto de personal trainer ou geração de dietas por IA.
  - Pacote de sons customizados ou alteração das animações 3D dos 121 exercícios.

---

## 2. Requisitos Não-Funcionais e Premissas (Assumptions)

- **Performance *(premissa)*:** interações locais no treino ativo (troca rápida, PR ao vivo, aquecimento, anilhas, filtros) em `< 50 ms`; geração via Gemini em `< 8 s` com *timeout* de `12 s` acionando automaticamente o motor offline.
- **Escala e custo *(premissa)*:** uso pessoal e grupos pequenos/médios (dezenas a centenas de usuários); *rate limit* no Worker de até **10 gerações/dia por usuário autenticado** para proteger a cota da API Gemini.
- **Segurança e privacidade *(premissa)*:** o endpoint `/api/ai/generate-workout` exige JWT válido da conta Supabase do usuário; `GEMINI_API_KEY` existe exclusivamente como *secret* no Worker Cloudflare; nenhum dado pessoal sensível (e-mail, fotos, nome) é enviado ao modelo — apenas os parâmetros estruturados do wizard.
- **Confiabilidade *(premissa)*:** em `503 AI_NOT_CONFIGURED` (sem chave cadastrada), erro de rede, cota excedida (`429`), erro `5xx` ou modo offline, o gerador cai de forma transparente no `OfflineWorkoutGenerator` determinístico.
- **Manutenção e compatibilidade *(premissa)*:** novos campos (`isFavorite`, `keepScreenOnDuringWorkout`, `quickWeightStepKg`) são opcionais com defaults no `BackupDataPayloadDto` (`schemaVersion: 1` preservado), permitindo sincronização segura entre Android `v1.8.0`, `v1.9.0` e PWA sem migração destrutiva.

---

## 3. Decision Log

| Decisão | Escolha | Alternativas consideradas | Motivo |
|---|---|---|---|
| **Plataformas** | Android + PWA iOS em paridade | Apenas Android; apenas PWA | Experiência consistente para quem alterna entre os dois aparelhos. |
| **Escopo de QoL** | 4 frentes (Treino Ativo, Fichas/Rotina, Paridade PWA, Catálogo/Evolução) + Gerador de Fichas | Apenas agilidade manual sem IA | Cobrir atrito real na academia e acelerar criação de treinos completos. |
| **Estratégia imediata para IA** | Motor determinístico offline ativo desde já até configurar `GEMINI_API_KEY` | Exigir chave agora; exigir chave do usuário nas configurações | Entregar valor imediato sem bloquear publicação nem expor segredos. |
| **Arquitetura (Opção A)** | Backup retrocompatível (`schemaVersion: 1`) + rota `/api/ai/generate-workout` no Worker Cloudflare `abacatudo-fit` | Opção B: Supabase Edge Function + `schemaVersion: 2`; Opção C: 100% local sem endpoint pronto | Reutiliza a hospedagem Cloudflare já publicada, não altera o Postgres compartilhado com Abacatudo Receitas e deixa o canal de IA pronto para ativação via *secret*. |

---

## 4. Design Consolidado

### 4.1 Bloco 1 — Arquitetura, Dados e Compatibilidade de Backup

- **Campos opcionais retrocompatíveis (`schemaVersion: 1` preservado):**
  - `Exercise`: `isFavorite: Boolean` (`0 | 1` no Room e no JSON de backup, padrão `0`).
  - `Preferences`: `keepScreenOnDuringWorkout: Boolean` (padrão `true`) e `quickWeightStepKg: Double` (padrão `2.5`).
  - Tanto `kotlinx.serialization` (`ignoreUnknownKeys = true` + defaults) no Android quanto `backupContract.ts` na PWA leem backups antigos sem erro e aplicam defaults automaticamente.
- **Migrações locais sem perda de dados:**
  - **Android (Room):** migração incremental `ALTER TABLE exercises ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0` + novas chaves em `FitPreferencesStore`.
  - **PWA (Dexie):** `version(2)` adicionando índice `isFavorite` em `exercises` com `upgrade()` preservando treinos, fichas, medidas e fotos existentes.
- **Módulos de domínio espelhados (Kotlin + TypeScript):**
  - `PlateCalculator`, `WarmupGenerator`, `LivePrDetector`, `ExerciseSwapRecommender`, `WeeklyRoutineAnalyzer` e `OfflineWorkoutGenerator`.
- **Worker Cloudflare unificado (`pwa/worker/index.ts`):**
  - Roteamento `run_worker_first: ["/api/*"]`: assets estáticos continuam servidos direto da borda sem custo de Worker; apenas `/api/ai/generate-workout` invoca o Worker (com `observability.enabled` + `traces.enabled` com `headSamplingRate: 0.05` em `cloudflare.config.ts`).

### 4.2 Bloco 2 — QoL no Treino Ativo + Paridade PWA ↔ Android

- **Troca rápida de exercício (aparelho ocupado):** ação *Trocar* abre lista ordenada por afinidade (mesmo `primaryMuscle`, priorizando favoritos e equipamentos alternativos) e substitui o exercício no treino ativo **preservando séries e descanso**, com opção de manter ou limpar cargas.
- **Gerador de séries de aquecimento (1 toque):** ação *+ Aquecimento* lê a carga da 1ª série válida (ou do último treino) e insere séries `Aq` progressivas (`40% × 10`, `60% × 6`, `80% × 3`, arredondadas ao passo de `2,5 kg`) antes da 1ª série de trabalho.
- **Ajuste rápido de carga e cópia:** botões compactos `-step / +step` (configurável em Perfil: `1 / 2 / 2,5 / 5 kg`) + atalho *Aplicar carga nas próximas séries*.
- **Indicador de PR ao vivo:** ao concluir série válida, `LivePrDetector` compara carga máxima e 1RM estimado (Epley) com o histórico; em novo recorde, exibe selo dourado `PR!` e toast sutil.
- **Edição rápida de descanso + Desfazer (Undo):** toque no chip `Descanso Xs` abre presets (`30 / 60 / 90 / 120 / 150 / 180 s`); exclusão de série ou exercício exibe barra *Desfazer* por `5 s` antes de persistir a remoção definitiva.
- **Tela sempre acesa:** `FLAG_KEEP_SCREEN_ON` (Android) e `navigator.wakeLock.request('screen')` (PWA, com reaquisição em `visibilitychange` e fallback silencioso se bloqueado no iOS).
- **Paridade trazida do Android para a PWA:** calculadora de anilhas com prévia visual da barra, chip `Última: 80kg×10`, sugestão de progressão, barra de progresso `X/Y séries + volume`, cronômetro inline em séries de tempo e atalho `+ Bi-set`.

### 4.3 Bloco 3 — Gestão Inteligente de Fichas, Catálogo e Evolução

- **Resumo semanal no topo da aba `Treinar`:** card compacto com progresso da meta semanal (`X / N dias` + indicadores Seg–Dom), *streak* semanal atual e **próximo treino sugerido** na rotação das fichas (com botão *Iniciar agora*).
- **Duplicar ficha:** ação *Duplicar* cria `"<Nome> (cópia)"` com todos os exercícios, metas, bi-sets e descansos.
- **Atualizar ficha ao finalizar treino:** se o treino originado de uma ficha divergir estruturalmente (exercício trocado/adicionado/removido ou contagem de séries alterada), o modal de conclusão exibe o checkbox opcional **"Atualizar ficha com essas alterações"** (desmarcado por padrão).
- **Catálogo com Favoritos:** estrela (`isFavorite`) nos cards e no detalhe dos 121 exercícios + filtro rápido **Favoritos** na aba `Exercícios` e nos seletores de adicionar/trocar exercício.
- **Evolução semanal e por exercício:** bloco **Músculos na semana** (séries válidas concluídas nos últimos 7 dias por `MuscleGroup` em barras horizontais) e modal de **evolução por exercício** (gráfico de carga máxima / 1RM estimado + últimas 10 execuções) ao tocar em um item de PR/histórico.

### 4.4 Bloco 4 — Gerador de Fichas (Motor Offline + Worker IA), Casos de Borda e Testes

- **Wizard de Geração (`Treinar → Gerar ficha inteligente`):**
  - Entradas: objetivo (`Hipertrofia`, `Força`, `Condicionamento`, `Mobilidade`), nível (`Iniciante`, `Intermediário`, `Avançado`), dias/semana (`2–6`), duração (`30 / 45 / 60 / 75 min`), equipamentos disponíveis (`Academia completa`, `Halteres e banco`, `Peso corporal/Casa`, `Máquinas/Polia`) e foco opcional.
- **Fluxo híbrido:**
  1. App chama `POST https://abacatudo-fit.abacatudo.workers.dev/api/ai/generate-workout` com JWT Supabase (*timeout* `12 s`).
  2. Worker valida o JWT em `/auth/v1/user`, aplica *rate limit* (`10/dia` por usuário) e, quando `env.GEMINI_API_KEY` estiver configurado, chama a Gemini API com `responseSchema` restrito aos 121 slugs reais + sanitização pós-resposta.
  3. Sem chave (`503 AI_NOT_CONFIGURED`), em erro/cota (`429`/`5xx`) ou offline, o app executa automaticamente o `OfflineWorkoutGenerator` determinístico (divisões `Full Body / Upper-Lower / PPL / Upper-Lower-PPL`, volume por nível, filtro real de equipamentos e **100% slugs válidos dos 121 exercícios**) com aviso *"Gerado no modo offline inteligente"*.
- **Prévia editável:** permite revisar fichas geradas, remover/trocar qualquer exercício e salvar todas com 1 toque.
- **Casos de borda:**
  - *Slug alucinado pela IA:* substituído pelo exercício válido mais próximo do mesmo `primaryMuscle`.
  - *Wake Lock negado / app em background:* degradação silenciosa sem erro.
  - *Migrações e backups antigos:* preservação integral dos dados no Room/Dexie e leitura limpa de backups `v1.8.0`.
- **Estratégia de testes:**
  - Unitários em **JUnit (Android)** e **Vitest (PWA)** cobrindo `PlateCalculator`, `WarmupGenerator`, `LivePrDetector`, `ExerciseSwapRecommender`, `WeeklyRoutineAnalyzer`, `OfflineWorkoutGenerator`, `backupContract` retrocompatível e `worker/index.ts`.
  - Integração/E2E: **Playwright** (`390×844`) na PWA + `testDebugUnitTest` e `assembleDebug` no Android.
