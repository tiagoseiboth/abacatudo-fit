# Abacatudo Fit — Design da PWA para iOS (v1)

> **Data:** 2026-12-21  
> **Base Android de referência:** `v1.8.0` (build 12)  
> **Status:** Design validado (brainstorming concluído — pronto para planejamento de implementação)

---

## 1. Resumo do Entendimento

- **O que será construído:** versão **PWA para iOS** do **Abacatudo Fit**, localizada na pasta `pwa/` dentro do próprio repositório `abacatudo-fit`, gerando um build estático 100% portável para qualquer hospedagem HTTPS (Cloudflare Pages/Workers, GitHub Pages, Vercel, Netlify ou domínio próprio).
- **Por que existe:** permitir que usuários de iPhone instalem o Abacatudo Fit na Tela de Início (modo *standalone*) sem depender de App Store ou conta Apple Developer, mantendo paridade funcional e de dados com o app Android `v1.8.0`.
- **Para quem é:** atletas e usuários do ecossistema Abacatudo (Android + iOS), incluindo quem alterna entre aparelhos e quem participa dos grupos privados compartilhados com o **Abacatudo Receitas**.
- **Escopo funcional da v1 (paridade das 5 abas + Auth):**
  1. **Auth obrigatória** via Supabase (login persistente até troca explícita ou logout).
  2. **Treinar:** fichas de treino, treino livre, treino ativo (séries `Aq`/trabalho/`D`/`F`, carga, reps, RPE/RIR, bi-sets, tempo/distância), exportação/importação `.abafit-treino.json` e timer de descanso baseado em timestamp real + alerta sonoro Web Audio em foco.
  3. **Exercícios:** catálogo completo dos **121 exercícios em `pt-BR`** reutilizando diretamente a engine 3D (`app/src/main/assets/viewer3d/`) como fonte única de verdade.
  4. **Evolução:** histórico de sessões, PRs (1RM estimado), peso corporal, medidas e fotos de progresso com visualização **full-screen** e **comparação lado a lado**.
  5. **Amigos:** grupos privados compartilhados com o **Abacatudo Receitas**, feed de check-ins de treino, visualização de calorias/refeições dos amigos, desafios, ranking e convites via RPCs existentes do Supabase + Realtime.
  6. **Perfil:** conta Supabase, sub-tela de **Backup em nuvem** permanente (compatível com o formato do Android + restauração/backup manual), tema (Sistema/Claro/Escuro), descanso padrão, som, RPE padrão e meta semanal.
- **Restrições-chave:** offline-first na academia via IndexedDB + Service Worker; compatibilidade bidirecional com o backup do Android no Supabase; identidade visual verde-abacate do Android adaptada à ergonomia do Safari/iOS (`safe-area`, inputs `>= 16px`, guia de instalação no Safari).
- **Não-objetivos explícitos (fora da v1):**
  - Publicação nativa na Apple App Store.
  - Servidor próprio / backend customizado além da instância Supabase já existente.
  - Web Push / notificações em tela bloqueada via VAPID + Edge Function (previsto apenas como possível evolução futura).
  - Widgets nativos da tela inicial do iOS.
  - Priorização de backup completo `.zip` local (na v1 entram backup em nuvem permanente e exportação/importação leve `.abafit-treino.json`; `.zip` local completo fica secundário/opcional).

---

## 2. Requisitos Não-Funcionais e Premissas (Assumptions)

- **Performance *(premissa)*:** interface fluida a 60 fps no Safari iOS; visualizador 3D WebGL operando em instância única *lazy-loaded* (montada apenas ao abrir o detalhe do exercício e destruída ao fechar para preservar memória do Safari no iPhone, visando 30–60 fps).
- **Escala e armazenamento *(premissa)*:** uso pessoal e grupos privados pequenos/médios (dezenas a centenas de usuários); fotos de progresso e check-in comprimidas em JPEG no cliente (máx. `1600 px`, qualidade `0.82`) antes de persistir no IndexedDB e enviar ao Supabase Storage, reduzindo imagens de ~5 MB para ~250 KB e respeitando limites do Safari iOS.
- **Offline e confiabilidade *(premissa)*:** app shell, catálogo dos 121 exercícios, `human_athletic.glb` e scripts 3D cacheados via Service Worker (Workbox) para uso sem internet na academia; estado do treino ativo e timestamp do timer persistidos continuamente em IndexedDB; sincronização automática ao concluir treino, atualizar medidas/fotos ou recuperar conexão.
- **Segurança e privacidade *(premissa)*:** reutilização integral da autenticação Supabase e das políticas RLS já existentes no projeto; apenas `SUPABASE_URL` e `SUPABASE_PUBLISHABLE_KEY` públicas ficam no cliente (nenhum segredo privado embutido); comunicação estritamente via HTTPS.
- **Manutenção *(premissa)*:** pasta `pwa/` no monorepo consumindo `app/src/main/assets/viewer3d/` e extraindo os 121 exercícios diretamente dos seeds Kotlin via script automatizado no `predev`/`prebuild`, evitando duplicação manual.

---

## 3. Decision Log

| Decisão | Escolha | Alternativas consideradas | Motivo |
|---|---|---|---|
| **Escopo da v1** | Paridade completa das 5 abas principais + Auth Supabase | MVP focado apenas em Treinar/Exercícios; paridade + layout desktop dedicado | Entregar experiência completa no iPhone desde a primeira versão sem retrabalho arquitetural. |
| **Hospedagem** | Build estático 100% portável (qualquer host HTTPS) | Travar agora em Cloudflare Pages/Workers ou GitHub Pages | Adia escolha de provedor (YAGNI) sem acoplar o código da PWA a um host específico. |
| **Organização do código** | Pasta `pwa/` no monorepo `abacatudo-fit` | Repositório separado `abacatudo-fit-pwa` | Mantém `viewer3d/` e os 121 exercícios com fonte única de verdade; qualquer ajuste 3D vale automaticamente para Android e iOS. |
| **Offline e Sync** | IndexedDB offline-first + 100% compatível com o contrato de backup do Android no Supabase | Sync isolado da PWA; modo online-first | Permite alternar entre Android e iPhone preservando treinos, medidas e fotos, além de funcionar sem sinal na academia. |
| **UX e plataforma iOS** | Mesma identidade visual verde-abacate do Android adaptada à ergonomia iOS *standalone* | Visual Apple HIG redesenhado; incluir Web Push VAPID na v1 | Mantém consistência visual entre plataformas e evita complexidade de VAPID + Edge Function na v1. |
| **Stack & motor 3D** | **Opção A:** React + TypeScript + Vite (`vite-plugin-pwa`) + Dexie.js + `viewer3d/` em `<iframe>` isolado | Preact + `idb` com `viewer3d/` no DOM; Vanilla TypeScript | Produtividade para 5 abas complexas, zero alterações no `viewer3d/` do Android (sem risco de regressão) e descarte imediato do contexto WebGL ao fechar o `<iframe>` no Safari iOS. |
| **Portabilidade local** | Exportação/importação `.abafit-treino.json` + backup em nuvem permanente | Exigir backup `.zip` local completo já na v1 | Leve e prático no iOS; nuvem garante restauração total de treinos e mídias (`.zip` local fica opcional/secundário). |

---

## 4. Design Consolidado

### 4.1 Arquitetura Geral, Monorepo e Ponte 3D

```text
abacatudo-fit/
├── app/src/main/assets/viewer3d/      # Fonte única de verdade (Three.js + GLB + 121 specs)
├── app/src/main/kotlin/.../catalog/   # Seeds Kotlin dos 121 exercícios
└── pwa/
    ├── scripts/sync-shared-assets.mjs # Roda no predev/prebuild:
    │                                  #  1) extrai 121 exercícios -> src/data/catalogSeed.json
    │                                  #  2) copia viewer3d/ -> public/viewer3d/
    ├── public/
    │   ├── icons/                     # Ícone do abacate (180x180 Apple Touch, 192, 512 maskable)
    │   └── viewer3d/                  # Gerado no build (gitignored para não duplicar binários)
    └── src/
        ├── app/                       # Shell, Router de 5 abas, AuthGuard, iOS Install Banner
        ├── data/                      # Dexie (IndexedDB), Supabase clients, CloudSync, Catalog
        ├── domain/                    # Cálculos (1RM/PR, volume, timer timestamp, validações)
        └── features/                  # treinar | ativo | exercicios | evolucao | amigos | perfil
```

**Integração com `viewer3d/` (zero modificações no Android):**
- Como `public/viewer3d/index.html` é servido na **mesma origem** da PWA, `<ExerciseViewer3D />` monta um `<iframe>` sob demanda apenas quando o usuário abre um exercício (ou a visualização 3D dentro do treino ativo).
- Controles de exercício, tema (claro/escuro), velocidade (`0.25x–1.5x`), play/pause, scrubber de fase e presets de câmera (`3/4 Iso`, `Lateral`, `Frente`, `Topo`) operam diretamente via `iframe.contentWindow.fit3d`, seguindo o mesmo contrato já validado no estúdio de revisão.
- Ao desmontar `<ExerciseViewer3D />`, o `<iframe>` é removido do DOM, liberando a memória WebGL e do `human_athletic.glb` no Safari iOS.

### 4.2 Banco Local (IndexedDB/Dexie) e Sync Bidirecional com o Android

**Tabelas Dexie espelhando o Room (`BackupPayloadModels.kt`):**
- `exercises` (seed inicial dos 121 exercícios + customizados/notas) e `exerciseMedia`
- `templates` e `templateExercises` (fichas, ordem, metas de séries/reps e grupos de bi-set)
- `sessions`, `sessionExercises` e `sessionSets` (treinos concluídos e **treino ativo persistido a cada toque**)
- `bodyMeasurements` e `progressPhotos`
- `mediaBlobs` (`Blob` JPEG comprimido localmente, indexado por `relativePath` + `sha256`)
- `pendingCheckins` (fila offline de check-ins de treino para envio automático ao voltar online)
- `preferences` e `authSession` (sessão Supabase persistida até logout explícito ou troca de conta)

**Compatibilidade total com o backup em nuvem do Android (`SupabaseFitClient`):**
- Reutiliza exatamente o mesmo contrato de `BackupManifestDto`, `data.json` e objetos de mídia deduplicados por `sha256` nos endpoints de backup e Supabase Storage (zero migrations novas no Supabase).
- **Novo dispositivo / conta autenticada:** consulta `fetchBackupMetadata()`; se houver backup remoto para o `userId` (ou banco local vazio), oferece restauração em 1 toque baixando `manifest.json`, `data.json` e mídias ausentes localmente.
- **Backup automático:** dispara ao abrir o app online, ao concluir treino e ao atualizar medidas/fotos — enviando apenas `manifest.json`, `data.json` e mídias cujo `sha256` ainda não existe no Storage.
- **Compressão no cliente:** fotos capturadas ou selecionadas passam por decodificação e redimensionamento em `<canvas>` (máx. `1600 px`, JPEG qualidade `0.82`) antes de serem salvas em `mediaBlobs` e enviadas ao Storage.

### 4.3 Experiência iOS Standalone, 5 Abas e Timer de Descanso

**Configuração iOS-first:**
- `manifest.webmanifest` com `display: "standalone"`, `theme_color` sincronizada ao tema (claro/escuro), `apple-touch-icon` (`180×180`), ícones `192`/`512` maskable e meta tags `apple-mobile-web-app-capable` + `viewport-fit=cover`.
- Layout em `100dvh` com `env(safe-area-inset-top)` / `env(safe-area-inset-bottom)`, alvos táteis `>= 44×44 px` e inputs com `font-size >= 16px` (impede zoom automático do Safari ao digitar carga/reps).
- **Banner guiado de instalação:** detecta iOS Safari fora do modo *standalone* e exibe orientação dispensável (*Compartilhar → Adicionar à Tela de Início*).

**As 5 abas inferiores:**
1. **Treinar:** gerenciamento e ordenação de fichas, criação/edição, importar/exportar `.abafit-treino.json`, início de treino livre ou por ficha. **Treino Ativo:** registro rápido de séries (`Aq`, trabalho, `D`, `F`), carga, reps, RPE/RIR, bi-sets, acesso rápido ao 3D e modal de conclusão com opção de publicar check-in com foto.
2. **Exercícios:** busca e filtros por grupo muscular/equipamento sobre os **121 exercícios**, tela de detalhe com `<ExerciseViewer3D />`, instruções, erros comuns e notas pessoais.
3. **Evolução:** histórico de sessões, PRs (1RM estimado), peso/medidas, galeria de fotos de progresso com visualização **full-screen** e **comparação lado a lado**.
4. **Amigos:** integração direta com os mesmos RPCs do `SupabaseSocialHubClient` (grupos do **Abacatudo Receitas**, feed de check-ins de treino + calorias/refeições dos amigos, ranking/desafios e convites), com atualização via `visibilitychange` e Supabase Realtime.
5. **Perfil:** conta Supabase (trocar conta / sair), sub-tela **Backup em nuvem** (sempre ativo + status remoto + backup/restauração manual), tema (Sistema/Claro/Escuro), descanso padrão, som, RPE padrão e meta semanal.

**Timer de descanso resiliente:**
- Persiste `restEndsAtEpochMs` em IndexedDB/localStorage; ao retornar de segundo plano/recarregamento no Safari, recalcula o tempo restante pelo relógio real.
- Controles fixos `-15s`, `+30s` e `Pular` no treino ativo + alerta sonoro via **Web Audio API** (desbloqueado no primeiro toque do usuário) quando em foco, exibindo aviso transparente sobre a limitação do iOS para vibração e alarmes em tela bloqueada em PWAs.

### 4.4 Tratamento de Erros, Casos de Borda no Safari iOS e Testes

**Casos de borda e mitigação:**
1. **Eviction de IndexedDB/Cache no iOS:** chama `navigator.storage?.persist?.()` e, caso o armazenamento local volte vazio para uma conta autenticada (ex.: após longo período sem abrir fora do modo standalone ou reinstalação), detecta automaticamente o backup remoto no Supabase e oferece restauração em 1 toque.
2. **Conflito Android ↔ iOS na nuvem:** antes de sobrescrever o backup remoto, compara `updatedAtIso` e `manifestSha256` do servidor com `lastSyncedManifestSha256` local. Havendo versão remota mais recente, solicita confirmação explícita (*Restaurar da nuvem* ou *Sobrescrever com este aparelho*).
3. **Sessão expirada / offline na academia:** refresh automático do JWT Supabase em `401` protegido por mutex (mesma lógica do `SupabaseFitClient`). Sem rede, o app **nunca desloga** nem bloqueia o treino — segue operando offline e reenfileira sync e check-ins para quando `online` ou `visibilitychange` disparar.
4. **Falha WebGL / memória baixa no iPhone:** se o `<iframe>` do `viewer3d/` emitir erro WebGL ou exceder timeout ao carregar `human_athletic.glb`, exibe fallback com dados do exercício, músculos alvo, instruções e botão *Tentar carregar 3D novamente*.
5. **Fotos HEIC/HEIF no iPhone:** `<input type="file" accept="image/*">` entrega imagem decodificável pelo browser (`createImageBitmap` / `<img>` → `<canvas>` → JPEG), padronizando 100% das mídias em JPEG compatível com o Android.

**Estratégia de testes:**
- **Unitários (`Vitest`):** cálculos de 1RM/PR/volume, cálculo do timer baseado em `restEndsAtEpochMs`, fila offline de check-ins e validação de schema do contrato `BackupManifestDto` + `data.json` (paridade com `BackupPayloadModels.kt`).
- **E2E (`Playwright`, viewport iPhone `390×844`):** fluxo das 5 abas, criação de ficha, treino ativo + séries + timer, abertura/desmontagem do visualizador 3D (0 erros de console), comparação lado a lado de fotos e transição offline → online.
- **Build & precache:** `npm run build` verificando `manifest.webmanifest`, ícones Apple Touch/maskable, geração do Service Worker Workbox e integridade de `public/viewer3d/`.
