# Design Final — Visualizador 3D de Execução de Exercícios (Abacatudo Fit)

> **Status:** Design validado em `/brainstorming`  
> **Skills consultadas:** `skill-router`, `brainstorming`, `threejs-fundamentals`, `threejs-geometry`, `threejs-materials`, `threejs-animation`, `verification-before-completion`

---

## 1. Resumo de Entendimento (Understanding Summary)

- **O que será construído:** Um visualizador **3D interativo de execução de exercícios** com manequim anatômico estilizado (volume corporal suave PBR, sombreamento, destaque dinâmico de músculos primários e secundários, e equipamentos 3D), cobrindo **todos os 121 exercícios** (77 chaves de animação, incluindo as 2 faltantes `stair_climber` e `hammer_curl`) mais fallback automático por grupo muscular para exercícios customizados.
- **Por que existe:** Eliminar qualquer dúvida de postura, pegada, amplitude e trajetória durante o treino, substituindo o boneco 2D de linhas em 2 vistas fixas.
- **Para quem é:** Usuários do **Abacatudo Fit** na academia, tanto ao estudar execuções na aba **Exercícios** quanto durante um **Treino Ativo**.
- **Experiência e controles:** Rotação **360° livre** (arrastar + pinça para zoom), atalhos rápidos de câmera (**3/4, Lateral, Frontal, Superior**), **Play/Pause**, velocidade (**0,5x / 1x**), **scrubber manual** da repetição (`0%–100%`) com rótulo e dica postural por fase e botão **Tela Cheia**.
- **Locais de acesso:** Tela de **Detalhe do Exercício** (`ExerciseDetailScreen.kt`) e **modal rápido** no **Treino Ativo** (`ActiveWorkoutScreen.kt`) sem sair do treino nem perder séries/cronômetro.
- **Restrições principais:** Funcionamento **100% offline** embutido no APK, todo conteúdo 3D gerado no próprio projeto, sem alterar o esquema Room (`version = 1`), sem tocar em `abacatudo-receitas` e sem manter arquivos `.py` ou `node_modules` no repositório.
- **Não-objetivos:** Sem miniaturas 3D na listagem do catálogo, sem editor de poses 3D para o usuário final, sem dependência de rede/CDN para carregar cena ou assets 3D.

---

## 2. Premissas e Requisitos Não Funcionais

- **Desempenho e bateria:** Alvo de ~60 FPS em aparelhos intermediários (`devicePixelRatio` limitado a `2`), com pausa automática do loop WebGL em `ON_PAUSE`/background ou saída de tela.
- **Compatibilidade e fallback:** Compatível com `minSdk = 26` até `targetSdk = 37`. O visualizador 3D **substitui** o bloco 2D na UI, mas o componente 2D existente (`ExerciseDualViewIllustration`) permanece como **fallback técnico silencioso** caso o dispositivo não suporte WebGL ou falhe ao inicializar a cena.
- **Privacidade e segurança:** `WebView` restrito exclusivamente ao `WebViewAssetLoader` local (`https://appassets.androidplatform.net/assets/viewer3d/`), sem acesso a `file://`, sem acesso a rede externa e sem permissões extras no `AndroidManifest.xml`.
- **Cobertura do catálogo:** 100% das 77 chaves usadas pelos 121 exercícios mapeadas para especificações 3D completas; exercícios customizados herdam uma demonstração padrão compatível com seu `primaryMuscle`.
- **Identidade visual:** Cores de fundo, superfícies, destaque primário/secundário e tipografia integradas aos temas claro e escuro da paleta Abacatudo (`Color.kt`).

---

## 3. Decision Log

| # | Decisão | Escolha adotada | Alternativas consideradas | Justificativa |
|---|---|---|---|---|
| 1 | Estilo visual 3D | Manequim anatômico estilizado PBR + músculos destacáveis + equipamentos 3D | Boneco geométrico minimalista; humanoide hiper-realista com pele/roupa | Melhor clareza anatômica e postural sem sobrecarregar o visual |
| 2 | Interação e controles | 360° livre + presets (`3/4`, `Lateral`, `Frontal`, `Superior`) + Play/Pause, `0,5x/1x`, scrubber por fase, dicas e Tela Cheia | Somente ângulos fixos; 360° apenas em Tela Cheia | Máxima flexibilidade para inspecionar qualquer detalhe da execução |
| 3 | Locais no app | Detalhe do Exercício + modal rápido no Treino Ativo | Apenas Detalhe; miniaturas 3D na lista | Alta utilidade na academia sem comprometer performance da lista |
| 4 | Offline e orçamento de APK | 100% offline dentro do APK (margem aceita até +15–40 MB; solução em ~2 MB) | Download sob demanda com cache | Funciona em academias sem sinal e sem servidor de assets |
| 5 | Origem dos assets 3D | Gerados no próprio projeto | Importar `.glb`/Mixamo externo; baixar modelo terceiro | Controle total das 77 animações, grupos musculares e equipamentos |
| 6 | Destino do visualizador 2D | Substituído pelo 3D (2D mantido apenas como fallback silencioso em erro WebGL) | Toggle manual 2D/3D na UI | Interface mais limpa e sem duplicidade |
| 7 | Arquitetura de renderização | **Abordagem 1:** Three.js (WebGL) 100% offline via `WebViewAssetLoader` + controles nativos em Compose | Google Filament nativo (JNI); renderizador 3D próprio em Compose Canvas | PBR real, alta manutenibilidade das 77 animações e validação visual direta no navegador antes de gerar o APK |

---

## 4. Arquitetura e Verificação

- **Assets locais (`app/src/main/assets/viewer3d/`):** `index.html`, `vendor/three.module.min.js`, `vendor/three.core.min.js`, `viewer.js`, `mannequin.js`, `equipment.js`, `animations.js`.
- **Integração Kotlin (`ui/illustration/`):** `Exercise3DRegistry.kt` (mapeamento das 77 chaves, presets, velocidades e fallback por `MuscleGroup`) e `Exercise3DViewer.kt` (`OrbitBlockingWebView`, `Exercise3DViewerCard`, `FullScreenExercise3DDialog`, `ExerciseQuick3DModal`).
- **Telas integradas:** `ExerciseDetailScreen.kt` (substituindo `ExerciseDualViewIllustration`) e `ActiveWorkoutScreen.kt` (modal rápido ao tocar no botão de execução).
- **Verificação:** Testes JUnit de cobertura 100% do catálogo e validação de JSON/fallback + validação matemática em Node.js + captura e inspeção visual em WebView de exemplos representativos antes da publicação.
