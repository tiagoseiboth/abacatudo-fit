# Design Técnico — Abacatudo Fit (Tracker de Academia Android + Integração GymRats)

**Data:** 2026-12-10  
**Aplicativo principal:** Abacatudo Fit (`com.abacatudo.fit`, `e:/projetos/abacatudo-fit`) — Android nativo (Kotlin + Jetpack Compose + Material 3)  
**Integração aditiva:** Abacatudo Receitas (`com.abacatudo.receitas`, `e:/projetos/abacatudo-receitas`, Room `v5 → v6`) + Supabase  
**Versão alvo inicial:** `v1.0.0` (`versionCode = 1`, Room DB `v1`)  
**Status:** Design validado (brainstorming concluído)  
**Skills consultadas nesta fase:** `skill-router`, `brainstorming`, `android-cli`

---

## 1. Resumo de Entendimento (Understanding Summary)

- **O que será construído:** um novo aplicativo Android dedicado à academia — **Abacatudo Fit** (`e:/projetos/abacatudo-fit`) — mantendo a identidade visual verde/orgânica da família Abacatudo (com suporte a tema `Sistema`, `Claro` e `Escuro`), acompanhado de duas migrations aditivas no Supabase e uma extensão mínima no `abacatudo-receitas` para exibir os detalhes completos do treino nos check-ins do feed de grupo.
- **Por que existe:** oferecer uma experiência rápida, completa e offline-first dentro da academia para montar fichas, executar treinos e acompanhar evolução sem depender de internet ou cadastro, mantendo a motivação social ao compartilhar foto e resumo detalhado do treino nos grupos privados estilo GymRats do Abacatudo Receitas, além de garantir backup seguro (local e na nuvem quando autenticado).
- **Público-alvo e distribuição:** uso pessoal, amigos e familiares, distribuído de forma simples via APK com autoatualização via GitHub Releases (`update.json` + validação SHA-256).
- **Escopo aprovado da v1 (Abacatudo Fit + integração):**
  - Criação/edição de fichas de treino e execução ativa com marcação de séries, repetições, exercícios concluídos, carga (`kg`), exibição da última carga/reps concluídas e opção de atualizar a ficha base ao finalizar se houver mudança estrutural.
  - Flexibilidade completa nas séries e exercícios: musculação (`WEIGHT_REPS`, `BODYWEIGHT_REPS`), tipos de série (`WARMUP`, `WORKING`, `FAILURE`, `DROPSET`), agrupamentos `bi-set`/`superset` (`supersetGroupId`), exercícios por tempo/cardio/mobilidade (`DURATION_ONLY`, `DURATION_DISTANCE`) e esforço percebido opcional (`RPE`/`RIR`).
  - Timer de descanso entre séries com aviso sonoro/vibração configurável e funcionamento em segundo plano com notificação na tela bloqueada.
  - Catálogo inicial ampliado (**~115–120 exercícios** em `pt-BR`) cobrindo todos os grupos musculares (incluindo **Antebraço** e seção dedicada de **Alongamento & Mobilidade**), criação de exercícios personalizados, **ilustrações vetoriais articuladas em 2 pontos de vista complementares** (`Lateral + Superior` ou `Lateral + Frontal`), mapa muscular vetorial (Frente + Costas), passo a passo textual, erros comuns e opção de anexar mídia local (foto/GIF/vídeo) ou link externo (ex.: YouTube).
  - Histórico cronológico de sessões concluídas, evolução/gráficos e recordes (PRs) por exercício, anotações rápidas por exercício/treino e registro local de peso corporal, medidas e fotos de progresso com comparação lado a lado.
  - Compartilhamento de ficha individual (`.abafit-treino.json` versionado `schemaVersion = 1` + texto formatado para WhatsApp).
  - **Backup completo local (`.zip`)** incluindo dados estruturados (`data.json` + `manifest.json`), `progress_photos/`, `exercise_media/` e `checkin_photos/` (sempre excluindo tokens de sessão Supabase).
  - Login **opcional** por e-mail/senha na mesma conta Supabase do Abacatudo Receitas para:
    1. Listar grupos e publicar check-in pós-treino (`1` foto de câmera/galeria → `N` grupos marcados) com duração, modalidade, legenda e snapshot detalhado opcional do treino.
    2. **Backup incremental completo e restauração explícita na nuvem** (bucket privado `fit-user-backups`, owner-only via RLS), incluindo `manifest.json`, `data.json`, `progress_photos/`, `checkin_photos/` e `exercise_media/`, disparado automaticamente **no Wi-Fi ao abrir o app** e **no Wi-Fi ao concluir um treino** (quando houver alterações pendentes desde o último `manifest_sha256` enviado), além de botão manual em *Perfil*.
- **Restrições-chave:**
  - Uso diário do Abacatudo Fit 100% offline e sem obrigatoriedade de login.
  - Preservar integralmente as regras de `e:/projetos/abacatudo-receitas/GEMINI.md`: exatamente **5 abas inferiores** (`Hoje`, `Receitas`, `Amigos`, `Histórico`, `Perfil`), Room com schema exportado e sem `fallbackToDestructiveMigration()`, nunca ler/expor/commitar `local.properties`, `keystore/`, `*.jks`, `*.keystore`, `*.apk` ou `*.aab`, usar apenas `SUPABASE_URL` e chave pública (`anon`/publishable) protegida por RLS, PowerShell 5.1, e executar `publish-release.ps1` no `abacatudo-receitas` somente após conclusão verificada e autorização do usuário.
  - Ambiente observado: `android` CLI, `adb`, Android SDK em `E:\Android\Sdk`, `java`, `node` e `npm` disponíveis; `flutter` ausente; `JAVA_HOME` vazio no shell (builds e testes devem resolver explicitamente o JDK 21).
- **Não-objetivos explícitos da v1:**
  - Lembretes agendados de dias de treino dentro do Abacatudo Fit (já existem no Abacatudo Receitas).
  - Integração com Google Health Connect ou Wear OS.
  - Sincronização simultânea em tempo real / merge automático multi-dispositivo (a nuvem cobre **check-ins em grupo** e **backup/restauração explícita**).
  - Sincronização bidirecional de medidas corporais com o `BodyMetricsRepository` do `abacatudo-receitas`.
  - Exibir feed social, ranking, desafios, *nudges* ou *Chamar GymBro* dentro do Abacatudo Fit (essa experiência permanece no Abacatudo Receitas).
  - Notificações push remotas (FCM), descoberta social pública e recursos de IA.

---

## 2. Requisitos Não-Funcionais, Premissas e Riscos

- **Desempenho:** abertura rápida, check de série em 1 toque no fluxo padrão, APK leve (ilustrações vetoriais em Compose `Canvas`), timer preciso mesmo em Doze/tela bloqueada, compressão de fotos de check-in em JPEG **≤ 300 KB** (`307_200` bytes, máx. `1080 px` no maior lado, compatível com `file_size_limit = 358400` do bucket `checkin-photos`) e compressão de fotos de progresso em JPEG **≤ 500 KB** (`512_000` bytes) para preservar nitidez sem esgotar a cota do Storage.
- **Escala:** histórico pessoal local com milhares de sessões/séries e dezenas a centenas de fotos; grupos privados pequenos/médios no Abacatudo (~2 a 30 participantes).
- **Segurança e Privacidade:**
  - Nenhum dado sai do aparelho sem login e ação/configuração explícita do usuário.
  - Ao publicar check-in nos grupos, há toggles independentes (ligados por padrão) para **Incluir lista de exercícios** e **Mostrar cargas (kg)**.
  - O timestamp EXIF `TAG_DATETIME_ORIGINAL` é lido *antes* da compressão para manter os selos transparentes (`Ao vivo`, `Galeria`, `Retroativo`), e metadados EXIF de **GPS são sempre descartados** antes de salvar ou enviar fotos de check-in e progresso.
  - Tokens de sessão Supabase **nunca** são gravados no `data.json`, no `.zip` local ou no bucket `fit-user-backups`.
  - No Supabase: RLS ativo (`TO authenticated`), `(select auth.uid())`, `REVOKE ALL FROM PUBLIC, anon`, RPCs `SECURITY DEFINER` com `SET search_path = ''`, e sanitização server-side em `private.sanitize_workout_details` (revogada de `public, anon, authenticated`). O bucket `fit-user-backups` usa `public = false` com políticas owner-only (`split_part(name, '/', 1) = (select auth.uid())::text`) — amigos e grupos nunca têm acesso aos backups ou fotos de progresso de terceiros, enquanto os arquivos organizados por `{user_id}/` ficam acessíveis no painel administrativo do Supabase para restauração assistida em casos de borda.
  - Validação estrita contra *Zip Slip* (*path traversal*) na restauração de `.zip` e validação rigorosa de caminhos relativos na restauração da nuvem.
- **Confiabilidade:** gravação contínua da sessão ativa no Room (fechar o app ou girar a tela não perde séries); cálculo de deadline do timer via `SystemClock.elapsedRealtime()` + `endEpochMs` persistido em DataStore; fila offline idempotente `pending_checkin_uploads` (`x-upsert: true`); backup na nuvem idempotente e incremental por hash `manifest_sha256` (só executa no Wi-Fi quando há alteração local pendente desde o último backup concluído, com `Mutex` anti-concorrência); compatibilidade retroativa com versões antigas do `abacatudo-receitas` e fallback automático `PGRST202` (11 → 10 argumentos) caso a nova migration ainda não tenha sido aplicada.
- **Compatibilidade e Premissas:** `minSdk = 26` (Android 8.0+), `compileSdk = 37` (`minorApiLevel = 2`), `buildToolsVersion = "37.0.0"`, `targetSdk = 37`, JDK 21 (`jvmToolchain(21)`), idioma `pt-BR` e unidades métricas (`kg`, `cm`, `km`). Repositório padrão de autoatualização do Abacatudo Fit: `tiagoseiboth/abacatudo-fit` (configurável via Gradle/`local.properties`).
- **Riscos e Pré-requisitos Conhecidos:**
  1. **Autoatualização em produção:** exige criação do repositório GitHub de `abacatudo-fit` e geração de keystore dedicada de release fora do Git.
  2. **Cota gratuita do Supabase Storage (1 GB compartilhado entre usuários):** vídeos anexados em exercícios podem consumir espaço rapidamente — mitigado por limite de `25 MB` por arquivo, compressão JPEG das fotos (`≤ 300 KB` check-in / `≤ 500 KB` progresso), upload incremental, aviso de tamanho e toggle opcional **Incluir vídeos anexados no backup na nuvem**.
  3. **Aplicação das migrations SQL:** `20261210120000_workout_checkin_details.sql` e `20261210121000_fit_user_backups.sql` precisam ser aplicadas no projeto Supabase para ativar detalhes no feed e backup na nuvem (antes disso, os apps degradam de forma amigável sem travar o uso local).
  4. **JDK no shell:** `JAVA_HOME` está vazio no ambiente Windows atual — scripts de build/teste devem resolver explicitamente o JDK 21.
  5. **Permissão `POST_NOTIFICATIONS` (Android 13+):** se negada, impede a notificação na tela bloqueada, mas o timer continua funcionando normalmente dentro do app.
  6. **Substituição na restauração:** restaurar um backup substitui o estado local inteiro — mitigado por extração/download em diretório temporário, validação SHA-256 e troca atômica somente após confirmação explícita do usuário.

---

## 3. Decision Log

| Decisão | Escolha aprovada | Alternativas descartadas | Motivo |
| :--- | :--- | :--- | :--- |
| Público e distribuição | Uso pessoal + amigos/família via APK com autoatualização via GitHub Releases (`update.json` + SHA-256) | APK manual sem atualização / Play Store / apenas uso próprio | Facilita manter todos os aparelhos atualizados seguindo o fluxo já validado no Abacatudo Receitas. |
| Relação com Abacatudo Receitas | App separado (**Abacatudo Fit**) + extensão no Supabase e no feed do Receitas para abrir detalhes do treino | Módulo dentro do Receitas / envio apenas via `Intent` / apenas legenda curta | Mantém o app de academia focado e offline-first sem inflar as 5 abas do Receitas, entregando a experiência GymRats completa. |
| Abordagem arquitetural | **Abordagem A:** repositório Gradle independente espelhando versões do Receitas + snapshot `jsonb` aditivo em `workout_checkins` | Módulo Gradle compartilhado / composite build (B) ou tabelas relacionais remotas para treinos (C) | Baixo acoplamento entre ciclos de release dos dois apps, intervenção mínima no Receitas e evolução simples via `schema_version`. |
| Armazenamento e autenticação | 100% offline-first local sem login obrigatório; login opcional (e-mail/senha do Abacatudo) só para grupos e backup em nuvem | Login obrigatório na nuvem / sem integração remota | Zero atrito durante o treino na academia e reaproveitamento direto das contas e grupos existentes. |
| Flexibilidade de treino | Completa: musculação, aquecimento/trabalho/falha/drop-set, bi-set/superset, cardio/tempo/distância e RPE/RIR opcionais | Apenas séries simples de peso/reps | Atende treinos reais variados desde a v1 sem poluir a interface padrão. |
| Demonstrações visuais | Renderizador vetorial articulado em Compose `Canvas` com **2 pontos de vista complementares** (`Lateral + Superior` ou `Lateral + Frontal`), fase início → fim animável, mapa muscular Frente + Costas, passo a passo e mídia local/link | Biblioteca de vídeos/GIFs embutidos ou apenas texto/vista única | Garante clareza postural na execução, APK leve, funcionamento 100% offline e extensibilidade por mídia do usuário. |
| Catálogo inicial | **~115–120 exercícios** em `pt-BR` com maior variedade por grupo muscular, incluindo **Antebraço** e seção dedicada de **Alongamento & Mobilidade** | Catálogo enxuto (~60 itens) sem mobilidade | Cobre praticamente qualquer ficha comercial ou livre já na primeira abertura e alinha com a categoria `mobility` do Abacatudo. |
| Timer em segundo plano | `RestTimerService` com `foregroundServiceType="specialUse"` + `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` + deadline monotônico/DataStore | `shortService` (limite rígido de 3 min) ou timer apenas em memória de UI | Suporta descansos longos (3–5+ min) sem ANR e mantém contagem regressiva confiável com tela bloqueada. |
| Compartilhamento e backup local | Ficha individual em `.abafit-treino.json` + texto WhatsApp; backup completo `.zip` em streaming incluindo `progress_photos/`, `exercise_media/` e `checkin_photos/`, sem tokens e com proteção *Zip Slip* | Backup JSON sem mídias / sem fotos de check-in | Permite restauração integral do histórico, mídias e fotos ao trocar de aparelho ou reinstalar o APK. |
| Backup na nuvem (Supabase) | Migration separada `20261210121000_fit_user_backups.sql`, bucket privado owner-only `fit-user-backups` com layout incremental por arquivo + `public.fit_user_backups`; disparo automático **no Wi-Fi ao abrir o app** e **no Wi-Fi ao concluir treino** (quando logado e com mudanças pendentes), mais botão manual e restauração explícita em *Perfil* | Upload de `.zip` monolítico / backup apenas manual / sync contínuo em tempo real | Evita reupload de fotos inalteradas, respeita cota do Storage, mantém arquivos acessíveis no painel do Supabase para casos de borda e evita consumo inesperado de dados móveis. |
| Identidade visual | **Abacatudo Fit** (paleta verde/orgânica do `Color.kt` do Receitas, tema `Sistema` / `Claro` / `Escuro` com alternância manual) | Visual escuro independente | Coesão direta com o ecossistema Abacatudo já conhecido pelos amigos. |
| Compatibilidade PostgREST da RPC | Substituir assinatura de `public.create_workout_checkin` por assinatura única de 11 parâmetros com `p_workout_details jsonb default null` no final | Sobrecarga de função no PostgreSQL (10 e 11 params) | Evita erro `PGRST203` de ambiguidade de assinatura no PostgREST e preserva clientes antigos com 10 parâmetros. |

---

## 4. Design Final

### 4.1 Arquitetura, Stack e Navegação

- **Projeto independente:** `e:/projetos/abacatudo-fit` (`applicationId = "com.abacatudo.fit"`), espelhando as versões validadas em `e:/projetos/abacatudo-receitas/gradle/libs.versions.toml`:
  - AGP `9.5.3`, Kotlin `2.3.20`, Compose BOM `2026.03.01`, Material 3 + `material-icons-extended`, Navigation Compose `2.10.2`, Room `2.8.5` (`ksp` `2.3.15`), DataStore Preferences `1.3.0`, OkHttp `5.5.1` (+ `mockwebserver`), `kotlinx-serialization-json` `1.13.0`, `androidx.exifinterface` `1.4.2`, JUnit `4.13.2`, `kotlinx-coroutines-test`, `sqlite-jdbc`.
- **Camadas e DI manual (`AppContainer`):**
  - `domain/`: modelos imutáveis, enums e calculadoras puras JVM (volume por série/exercício/sessão, 1RM estimado via Epley/Brzycki, detecção de PRs, última carga/reps concluídas, gerador de legenda `≤ 240` caracteres).
  - `data/local/`: Room v1 (`abacatudo_fit.db`, `exportSchema = true` em `app/schemas/`), DataStore (tema, preferências de timer/som/vibração, `localDataRevision` / `lastBackedUpRevision`, `lastBackedUpManifestSha256`, flags de compartilhamento/backup e sessão opcional do Supabase) e armazenamento privado em `filesDir/` (`progress_photos/`, `exercise_media/`, `checkin_photos/`).
  - `data/remote/`: cliente OkHttp enxuto para Supabase (login/cadastro opcional por e-mail/senha, refresh de JWT com `Mutex` em `401`, listagem de grupos do usuário, upload/download em `checkin-photos` e `fit-user-backups`, RPCs de check-in e manifesto de backup) e cliente `update.json` (GitHub Releases).
  - `data/transfer/`: exportador/importador de ficha individual (`.abafit-treino.json` / texto WhatsApp), empacotador/restaurador `.zip` em streaming com validação *Zip Slip* e `CloudBackupCoordinator`.
  - `core/`: `RestTimerService`, `ImageCompressor` (≤ 300 KB check-in / ≤ 500 KB progresso, strip EXIF GPS), `ApkInstallerHelper` e `ConnectivityObserver` (incluindo detecção de Wi-Fi validado).
  - `ui/`: Jetpack Compose + Material 3 utilizando os tokens da família Abacatudo (`Color.kt` do `abacatudo-receitas`) e alternância manual `Sistema` / `Claro` / `Escuro`.
- **Navegação no Abacatudo Fit (4 abas inferiores + telas empilhadas):**
  1. **Treinar:** lista de fichas (ex.: A/B/C/Upper/Lower/Mobilidade), iniciar treino livre, criar/editar/importar ficha e banner de destaque para retomar sessão em andamento.
  2. **Exercícios:** catálogo `pt-BR` com busca por texto e filtros por grupo muscular/equipamento/tipo, detalhe com ilustração em 2 vistas + mapa muscular, passo a passo, erros comuns, mídia/link próprio e histórico/PRs do exercício.
  3. **Evolução:** histórico cronológico de sessões, gráficos de volume/carga/PR por exercício e sub-aba **Corpo** (peso corporal, medidas e fotos de progresso com comparação lado a lado).
  4. **Perfil:** conta opcional do Abacatudo (login, grupos vinculados, fila de check-ins pendentes), configurações de descanso padrão/som/vibração, tema visual, **Backup local (`.zip`)**, **Backup na nuvem (Supabase)** e **Atualizações do app**.
  - **Telas secundárias/modais:** *Editor de Ficha*, *Treino Ativo* (com minibar persistente se o usuário navegar para outra aba sem encerrar a sessão), *Detalhe da Sessão* e *Finalizar & Postar no Abacatudo*.
- **Navegação no Abacatudo Receitas:** preservação integral das **5 abas inferiores** (`Hoje`, `Receitas`, `Amigos`, `Histórico`, `Perfil`); apenas a exibição de check-ins em `GrupoDetalheScreen` e `AgendaTreinoScreen` ganha a abertura dos detalhes do treino.

### 4.2 Modelo de Dados Local (`abacatudo_fit.db`, Room v1) e Catálogo Offline

- **Catálogo inicial ampliado (~115–120 exercícios em `pt-BR`):**

  | Grupo / Categoria | Quantidade prevista | Exemplos de cobertura |
  | :--- | :---: | :--- |
  | **Peito** | ~12 | Supino reto/inclinado/declinado (barra e halteres), máquina, crucifixo reto/inclinado, peck deck, crossover alto/médio/baixo, flexão de braço |
  | **Costas** | ~14 | Puxada frontal aberta/supinada/triângulo, barra fixa, remada curvada/cavalinho/serrote/baixa/máquina, pulldown com corda, face pull, levantamento terra, hiperextensão lombar |
  | **Ombros** | ~11 | Desenvolvimento barra/halteres/máquina/Arnold, elevação lateral halteres/polia/máquina, elevação frontal, crucifixo inverso halteres/máquina, encolhimento de trapézio |
  | **Bíceps** | ~7 | Rosca direta barra/W, alternada, martelo, concentrada, Scott, inclinada, polia baixa |
  | **Antebraço** | ~4 | Rosca punho, rosca punho invertida, rosca inversa, caminhada do fazendeiro (*farmer's walk*) |
  | **Tríceps** | ~9 | Tríceps pulley barra/corda, testa barra W/halteres, francês unilateral/polia, mergulho paralelo/banco, coice, supino fechado |
  | **Quadríceps** | ~12 | Agachamento livre/Smith/hack/frontal/taça (*goblet*), leg press 45°/horizontal, cadeira extensora, afundo, passada, búlgaro, sissy squat |
  | **Posterior e Glúteos** | ~12 | Stiff barra/halteres, terra romeno, mesa flexora, cadeira flexora, flexora em pé, elevação pélvica barra/máquina, coice na polia, abdutora, adutora, bom dia (*good morning*) |
  | **Panturrilha** | ~4 | Panturrilha em pé máquina/Smith, sentado (sóleo), no leg press, unilateral com halter |
  | **Abdômen e Core** | ~10 | Abdominal supra, infra, bicicleta, na polia alta, máquina, elevação de pernas pendurado, roda abdominal, prancha isométrica, prancha lateral, *pallof press* |
  | **Cardio** | ~8 | Esteira (caminhada/corrida/HIIT), bicicleta ergométrica, elíptico, simulador de escada, remo ergômetro, pular corda, *air bike*, corrida ao ar livre |
  | **Alongamento & Mobilidade** | ~16 | Mobilidade torácica (gato-vaca, rotação torácica), ombros (passagem com bastão, *sleeper stretch*), quadril (90/90, flexores/psoas, sapo), posterior/isquiotibiais, adutores, tornozelo na parede, alongamento de peitoral na parede, alongamento de dorsal, descompressão lombar |

- **Renderizador vetorial em 2 vistas + Mapa muscular:**
  - Cada exercício tem `illustrationKey` vinculada a um pose-engine vetorial articulado em Compose `Canvas`, exibindo **2 pontos de vista complementares lado a lado** (ou ampliáveis ao toque):
    - **Lateral + Superior** (ex.: supinos, crucifixo, remadas, elevação lateral — evidencia ângulo de cotovelos, retração escapular e trajetória da barra/halter).
    - **Lateral + Frontal** (ex.: agachamentos, terra/stiff, puxadas, desenvolvimento, roscas, tríceps, cardio, alongamentos — evidencia alinhamento de joelhos, coluna neutra, largura de pegada e simetria).
  - Mostra **posição inicial (traço fantasma)** → **posição final (sólido)**, setas de direção do movimento, guias visuais de postura e botão **Animar / Alternar fase**.
  - Complementado por **mapa muscular vetorial (Frente + Costas)** destacando músculo primário e secundários, instruções passo a passo, erros comuns e anexos opcionais do usuário (`filesDir/exercise_media/` ou link externo).

- **11 Entidades do Room (`abacatudo_fit.db`, v1, `exportSchema = true`):**
  1. `exercises`: `id`, `slug`, `name`, `primaryMuscle`, `secondaryMusclesCsv`, `equipment`, `trackingType` (`WEIGHT_REPS | BODYWEIGHT_REPS | DURATION_ONLY | DURATION_DISTANCE`), `illustrationKey`, `viewPairType` (`LATERAL_TOP | LATERAL_FRONT`), `instructionsText`, `commonMistakesText`, `defaultRestSec`, `externalVideoUrl`, `notes`, `isCustom`, `isArchived`, `updatedAtEpochMs`.
  2. `exercise_media`: `id`, `exerciseId` (FK `CASCADE`), `mediaType` (`IMAGE | GIF | VIDEO`), `relativePath`, `fileSizeBytes`, `createdAtEpochMs`.
  3. `workout_templates`: `id`, `name`, `description`, `defaultCategory` (`strength | cardio | running | sport | mobility | other`), `sortOrder`, `updatedAtEpochMs`.
  4. `template_exercises`: `id`, `templateId` (FK `CASCADE`), `exerciseId` (FK `RESTRICT`), `orderIndex`, `supersetGroupId`, `targetSetsCount`, `targetRepsLabel`, `targetDurationSec`, `restSec`, `notes`.
  5. `workout_sessions`: `id`, `templateId` (nullable), `title`, `category`, `startedAtEpochMs`, `finishedAtEpochMs` (`null` indica sessão ativa), `durationSec`, `notes`, `linkedCheckinId`, `checkinLocalPhotoPath`, `updatedAtEpochMs`.
  6. `session_exercises`: `id`, `sessionId` (FK `CASCADE`), `exerciseId` (nullable FK `SET_NULL`), `exerciseNameSnapshot`, `trackingTypeSnapshot`, `orderIndex`, `supersetGroupId`, `restSec`, `notes`.
  7. `session_sets`: `id`, `sessionExerciseId` (FK `CASCADE`), `orderIndex`, `setType` (`WARMUP | WORKING | FAILURE | DROPSET`), `weightKg`, `reps`, `durationSec`, `distanceKm`, `effortType` (`RPE | RIR`), `effortValue`, `isCompleted`, `completedAtEpochMs`.
  8. `body_measurements`: `id`, `measuredDate` (`YYYY-MM-DD`), `weightKg`, `bodyFatPercent`, `chestCm`, `waistCm`, `hipCm`, `armCm`, `thighCm`, `calfCm`, `notes`, `updatedAtEpochMs`.
  9. `progress_photos`: `id`, `takenDate` (`YYYY-MM-DD`), `poseTag` (`FRONT | SIDE | BACK | OTHER`), `relativePath`, `notes`, `createdAtEpochMs`.
  10. `cached_abacatudo_groups`: `groupId` (PK), `userId`, `name`, `iconKey`, `memberCount`, `updatedAtEpochMs` (limpo ao trocar de conta Supabase).
  11. `pending_checkin_uploads`: `checkinId` (PK), `sessionId`, `userId`, `workoutDate`, `category`, `durationMin`, `caption`, `localPhotoPath`, `photoSource`, `exifTakenAtIso`, `isRetroactive`, `groupIdsCsv`, `includeExercises`, `includeLoads`, `workoutDetailsJson`, `attemptCount`, `lastError`, `queuedAtEpochMs`.

### 4.3 Fluxo do Treino Ativo e Timer em Segundo Plano

- **Execução do treino:**
  - Iniciar uma ficha grava imediatamente uma `workout_session` com `finishedAtEpochMs = null` e cópia dos exercícios/séries em `session_exercises` e `session_sets`. Alterações no dia não modificam a ficha base; ao encerrar, caso haja divergência estrutural e a sessão tenha vindo de uma ficha, o app pergunta opcionalmente *"Atualizar ficha base?"*.
  - Cada série exibe referência da última ocorrência concluída daquele exercício (ex.: `Última: 60 kg × 10`), badge tocável do tipo (`Aq`, `1/2/3`, `D`, `F`), campos rápidos numéricos, botão de check em 1 toque e painel/chip opcional de **RPE/RIR** (oculto ou discreto por padrão para manter a tela limpa).
  - Exercícios `DURATION_ONLY` e `DURATION_DISTANCE` contam com entrada de tempo/distância e cronômetro inline opcional.
  - Exercícios com o mesmo `supersetGroupId` aparecem agrupados visualmente por barra lateral contínua.
  - Toda alteração persiste imediatamente no Room e incrementa `localDataRevision` no DataStore.
- **Timer de descanso (`RestTimerService`):**
  - Dispara automaticamente ao marcar uma série como concluída (se habilitado nas preferências), respeitando `restSec` do exercício ou o padrão global.
  - Declara `android:foregroundServiceType="specialUse"` com `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="Rest interval countdown timer between workout sets with lock-screen controls" />`, evitando o timeout fixo de `shortService`.
  - Usa deadline monotônico (`SystemClock.elapsedRealtime() + remainingMs`) + `endEpochMs` persistido em DataStore para sobreviver a bloqueio de tela e Doze.
  - Notificação nativa (`setUsesChronometer(true)`, `setChronometerCountDown(true)`) na tela bloqueada com ações **`-15s`**, **`+30s`** e **`Pular`**; ao zerar, reproduz alerta sonoro/vibração configuráveis e encerra o serviço automaticamente.

### 4.4 Transferência de Fichas e Backup Completo (Local `.zip` + Nuvem Supabase)

- **Compartilhamento de ficha individual:**
  - Exportação em arquivo `.abafit-treino.json` (`schemaVersion = 1`) via *ShareSheet*/SAF e opção de copiar resumo formatado para WhatsApp.
  - Importação valida schema, casa exercícios por `slug`/nome normalizado e cria automaticamente novos exercícios personalizados para itens desconhecidos.
- **Backup completo local (`.zip`):**
  - Escrito/lido em streaming com `ZipOutputStream` / `ZipInputStream`, contendo:
    - `manifest.json` (`schemaVersion`, `exportedAtIso`, `appVersion`, contagens e `sha256` por arquivo).
    - `data.json` (todas as entidades Room exceto cache de grupos da conta e **sem** tokens de sessão Supabase).
    - `progress_photos/` (JPEGs locais sem EXIF GPS).
    - `exercise_media/` (mídias locais anexadas pelo usuário).
    - `checkin_photos/` (fotos de check-in armazenadas localmente).
  - Restauração valida cada entrada contra *Zip Slip* (rejeitando `..`, caminhos absolutos ou fora da pasta destino), extrai em diretório temporário, confere integridade de `manifest.json`/`data.json` e só então aplica a substituição no banco e pastas privadas após confirmação explícita do usuário.
- **Backup incremental completo e restauração na nuvem (`20261210121000_fit_user_backups.sql`):**
  - **Tabela `public.fit_user_backups`:** `user_id` (PK FK `auth.users`), `schema_version`, `updated_at`, `sessions_count`, `media_count`, `total_bytes`, `manifest_sha256`; `REVOKE ALL FROM PUBLIC, anon`, `SELECT` apenas para `user_id = (select auth.uid())`, e escrita via RPC `public.upsert_fit_user_backup_manifest` (`SECURITY DEFINER`, `SET search_path = ''`).
  - **Bucket privado `fit-user-backups`:** `public = false`, `file_size_limit = 26214400` (25 MB por objeto), MIME types permitidos (`application/json`, `image/jpeg`, `image/png`, `image/webp`, `image/gif`, `video/mp4`) e políticas `SELECT`/`INSERT`/`UPDATE`/`DELETE` restritas exclusivamente ao dono (`split_part(name, '/', 1) = (select auth.uid())::text`).
  - **Layout incremental por arquivo no bucket:**
    - `{user_id}/manifest.json`
    - `{user_id}/data.json` (sem tokens)
    - `{user_id}/progress_photos/{arquivo}.jpg` (comprimido `≤ 500 KB`, sem GPS)
    - `{user_id}/checkin_photos/{checkin_id}.jpg` (inclui check-ins locais/privados; na restauração faz fallback para `checkin-photos/{user_id}/{checkin_id}.jpg` caso exista lá)
    - `{user_id}/exercise_media/{arquivo}` (fotos/GIFs/vídeos anexados até 25 MB, respeitando o toggle *Incluir vídeos anexados no backup na nuvem*)
  - **Política de disparo (`CloudBackupCoordinator`):**
    - **Automático no Wi-Fi ao abrir o app** e **automático no Wi-Fi ao concluir um treino**: executa somente se (a) houver sessão Supabase ativa, (b) a rede atual for Wi-Fi validado (`NET_CAPABILITY_TRANSPORT_WIFI` + `NET_CAPABILITY_VALIDATED`), e (c) houver alterações locais pendentes (`localDataRevision != lastBackedUpRevision` / `manifest_sha256` diferente). Protegido por `Mutex` para evitar corridas entre os dois gatilhos.
    - **Manual em *Perfil → Backup na nuvem*:** exibe data e tamanho do último backup remoto, botão **Fazer backup agora** (permite rodar em qualquer rede por ação explícita do usuário) e botão **Restaurar da nuvem** (baixa em staging, verifica hashes, pede confirmação e aplica atomicamente).

### 4.5 Integração Supabase e Abacatudo Receitas (`20261210120000_workout_checkin_details.sql`)

- **Migration SQL (`20261210120000_workout_checkin_details.sql`):**
  - Adiciona coluna `workout_details_json jsonb default null` em `public.workout_checkins` com constraint `CHECK (workout_details_json is null or (jsonb_typeof(workout_details_json) = 'object' and octet_length(workout_details_json::text) <= 65536))`.
  - Cria `private.sanitize_workout_details(p_details jsonb)` (`IMMUTABLE`, `SET search_path = ''`, `REVOKE ALL FROM PUBLIC, anon, authenticated`), validando `schema_version = 1`, `source_app = 'abacatudo_fit'`, `title` (`≤ 80`), `total_sets`, `total_volume_kg`, `hide_loads`, `exercises` (`≤ 60`) e `sets` (`≤ 40` por exercício, apenas séries concluídas: `set_type`, `weight_kg`, `reps`, `duration_sec`, `distance_km`, `effort_type`, `effort_value`). Quando `hide_loads = true`, zera/anula `weight_kg` e `total_volume_kg` no servidor antes de persistir.
  - Recria `public.create_workout_checkin` com assinatura única de 11 parâmetros (adicionando `p_workout_details jsonb default null` no final), mantendo compatibilidade com o Abacatudo Receitas.
  - Reaproveita integralmente `private.can_view_checkin(id)`, `private.is_blocked_between` e o bucket privado `checkin-photos` (`{user_id}/{checkin_id}.jpg`, JPEG `≤ 300 KB`).
- **Fluxo pós-treino no Abacatudo Fit:**
  - Usuário escolhe foto via **câmera** (`FileProvider` + `TakePicture`) ou **galeria** (`PickVisualMedia`); `ExifInterface.TAG_DATETIME_ORIGINAL` é lido antes da compressão e metadados GPS são removidos na recodificação (`≤ 300 KB`).
  - Legenda é pré-preenchida (`≤ 240` chars, ex.: título + séries + duração), permite selecionar `1..N` grupos do Abacatudo e apresenta 2 toggles independentes (ligados por padrão): **Incluir lista de exercícios** e **Mostrar cargas (kg)**.
  - Registra em `pending_checkin_uploads` e executa upload único (`x-upsert: true`) + RPC `create_workout_checkin`. Apenas séries concluídas entram no snapshot.
- **Extensão mínima no `abacatudo-receitas`:**
  - `AbacatudoDatabase` `v5 → v6` (`MIGRATION_5_6` + schema exportado `6.json`) adicionando coluna `workoutDetailsJson: String?` em `WorkoutCheckinEntity`.
  - Parse tolerante em `SupabaseWorkoutClient` (`ignoreUnknownKeys = true`), ignorando silenciosamente campos futuros.
  - Em `GrupoDetalheScreen` e `AgendaTreinoScreen`: quando `workoutDetails != null`, exibe chip resumo no card do check-in (ex.: `6 exercícios • 22 séries`) que abre um bottom sheet detalhado mostrando exercícios, bi-sets agrupados, séries, cargas (quando `hideLoads == false`), tempo/distância e RPE/RIR — preservando intactas as **5 abas inferiores**.

### 4.6 Autoatualização, Erros e Casos de Borda

- **Autoatualização no Abacatudo Fit:**
  - Espelha o pipeline do Abacatudo Receitas: `AppUpdateClient` + `AppUpdateManager` + `ApkInstallerHelper` verificando `update.json` no GitHub Release (`tiagoseiboth/abacatudo-fit`, configurável) ao abrir o app e manualmente em *Perfil → Atualizações do app*, com checagem de integridade **SHA-256** antes de chamar o instalador do sistema.
  - Inclui `scripts/publish-release.ps1` e `GEMINI.md` próprio no `abacatudo-fit` reforçando nunca commitar `local.properties`, `keystore/` ou APKs.
- **Tratamento de erros e casos de borda:**
  - **Offline / 401 na publicação de check-in:** permanece em `pending_checkin_uploads` para reenvio idempotente (`x-upsert: true`) e ação manual *Reenviar*. Refresh JWT usa `Mutex`; se o refresh expirar, preserva foto e fila e solicita novo login.
  - **Migration `workout_details` ausente (`PGRST202`):** fallback automático para chamada com 10 parâmetros, publicando foto + legenda curta sem travar o usuário.
  - **Backup na nuvem sem rede Wi-Fi:** disparo automático é ignorado silenciosamente; o usuário pode forçar pelo botão manual em *Perfil*. Objetos já idênticos pelo manifesto/nome não são reenviados desnecessariamente.
  - **Troca de conta Supabase no aparelho:** limpa `cached_abacatudo_groups` e sinaliza conta ativa antes de novo envio/backup, evitando misturar grupos ou sobrescrever backup de outro usuário.
  - **Soft-delete de exercício (`isArchived = true`):** excluir exercício já referenciado em sessões ou fichas oculta-o do seletor, preservando todo o histórico e gráficos passados.
  - **Finalizar sessão sem séries concluídas:** solicita confirmação para descartar a sessão em vez de sujar o histórico.
  - **Múltiplos treinos no mesmo dia:** suportados tanto localmente quanto em `workout_checkins` (cada sessão/check-in tem seu próprio UUID).
  - **Imagem corrompida ou mídia `> 25 MB`:** imagem corrompida é rejeitada com erro claro em `pt-BR` sem gravar órfãos; vídeos/arquivos `> 25 MB` recebem aviso explícito e não sobem para o Storage.

### 4.7 Estratégia de Testes

- **Suítes JVM em `abacatudo-fit`:**
  1. `WorkoutCalculatorsTest`: volume, 1RM, PRs, última carga/reps e geração de legenda `≤ 240` chars.
  2. `ExerciseCatalogSeedTest`: integridade dos ~115–120 exercícios em `pt-BR`, presença de Antebraço e Alongamento & Mobilidade, `illustrationKey` e `viewPairType` válidos para todos os itens.
  3. `TemplateTransferTest`: serialização/importação `.abafit-treino.json`, texto WhatsApp e auto-criação de exercícios faltantes.
  4. `ZipBackupManagerTest`: streaming completo com `progress_photos/`, `exercise_media/` e `checkin_photos/`, validação SHA-256, ausência de tokens e bloqueio de *Zip Slip*.
  5. `ImageCompressorTest`: limites `≤ 300 KB` (check-in) e `≤ 500 KB` (progresso) e remoção garantida de tags EXIF GPS.
  6. `RestTimerStateTest`: cálculo de deadline, ajustes `-15s`/`+30s`, pausa/pulo e sobrevivência a reinício.
  7. `SupabaseFitClientTest` (`MockWebServer`): login, grupos, refresh JWT com `Mutex` em `401`, upload único + RPC 11 args e fallback `PGRST202`.
  8. `CloudBackupCoordinatorTest`: disparo automático no Wi-Fi ao abrir o app, disparo no Wi-Fi ao concluir treino, bloqueio do automático em dados móveis, skip quando `manifest_sha256` não mudou, upload incremental, exclusão de tokens, upload de `checkin_photos/` e fallback de `checkin-photos/` na restauração.
  9. `ActiveWorkoutViewModelTest`: persistência contínua, atualização opcional da ficha base e fluxo pós-treino.
- **Suítes JVM em `abacatudo-receitas`:**
  1. `SupabaseWorkoutMigrationSecurityTest`: cobertura das duas novas migrations (`20261210120000_workout_checkin_details.sql` e `20261210121000_fit_user_backups.sql`) validando RLS, `(select auth.uid())`, `SET search_path = ''`, `REVOKE ALL FROM PUBLIC, anon`, `private.sanitize_workout_details`, `≤ 64 KB`, ocultação de cargas e políticas owner-only do bucket `fit-user-backups`.
  2. `Migration5To6Test`: preservação de dados `v5` na transição para `v6` e paridade com `6.json`.
  3. `SupabaseWorkoutClientTest`: parse tolerante de `workout_details_json` (incluindo campos desconhecidos futuros) e compatibilidade com check-ins sem JSON.
- **Validação final de build:** execução de `testDebugUnitTest` e `assembleDebug` (resolvendo JDK 21) nos dois projetos antes de concluir a futura implementação.

---

*Nota de processo: a skill `multi-agent-brainstorming` mencionada como hand-off opcional no template de `brainstorming` não está disponível neste ambiente.*
