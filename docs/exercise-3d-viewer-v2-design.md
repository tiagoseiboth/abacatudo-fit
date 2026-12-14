# Design v2 — Visualizador 3D com Malha Humana Contínua (`.glb`), IK e Auditoria 77/77

**Status:** Aprovado em brainstorming (`2026-12-14`)  
**Escopo:** Evolução do visualizador 3D offline do **Abacatudo Fit** (`app/src/main/assets/viewer3d/` e `Exercise3DViewer.kt`), mantendo compatibilidade integral com Room `version = 1` e sem alterar o projeto `abacatudo-receitas`.

---

## 1. Resumo de Entendimento (*Understanding Summary*)
- **O que será construído:** Substituição do manequim segmentado por cápsulas/esferas soltas por **1 modelo humano atlético contínuo (`.glb` *skinned* MakeHuman/MPFB2 CC0-1.0)** com destaque muscular anatômico pintado diretamente na malha, movido por **motor híbrido (clipes mocap MIT + solver analítico 2-Bone IK + travamento de contatos no mundo + estabilização de pegada por quaternions)** e integrado a **equipamentos 3D cinemáticos com âncoras compartilhadas e volumes de colisão**.
- **Problemas corrigidos na origem:**
  1. Corpo humano contínuo natural (sem juntas esféricas soltas).
  2. **Zero deslizamento** de membros apoiados (ex.: mãos e joelhos cravados no colchonete no `cat_cow`, pés plantados no chão/bancos/plataformas).
  3. **Zero atravessamento** entre corpo, solo, bancos e aparelhos via âncoras únicas (`station.getAnchors(phase)`) e auditoria geométrica de penetração.
  4. **Estabilidade de punhos e halteres** via `gripMode` em quaternions (corrigindo o giro anômalo no final da `lateral_raise` e similares).
  5. **Validação par-a-par das 77 animações** contra referências fotográficas/GIF públicas online antes de qualquer release.
- **Restrições e Não-Objetivos (*Non-Goals*):**
  - 100% offline em produção (`WebViewAssetLoader`), zero chamadas de rede externas e zero APIs/GIFs proprietários (`FitGif` e mídia `Gym visual` não são redistribuídos).
  - Orçamento de APK aprovado até `150 MB` (alvo real `~20–30 MB`).
  - Sem customização de avatar, sem tracking por câmera do celular e sem alterações em treinos/backup/social.

---

## 2. Requisitos Não Funcionais e Premissas
- **Carregamento e fluidez:** Carregamento inicial em `<= 1,5 s` e renderização fluida (`30–60 FPS`) em dispositivos Android intermediários, usando instância única em cache de `human_athletic.glb` e `pixelRatio <= 1,5`.
- **Confiabilidade e Fallback:** Timeout de segurança de `8 s` no `Exercise3DWebCanvas` com alternância silenciosa para `ExerciseDualViewIllustration` (2D) em caso de falha WebGL/GLB.
- **Portabilidade:** Nenhum arquivo `.py` no repositório, zero `node_modules` em git e `GLTFLoader` compatível tanto com WebView Android quanto com auditoria headless em Node.js.
- **Qualidade mensurável:**
  - Cobertura `77/77` chaves (`121/121` exercícios).
  - *Slip* máximo em contatos plantados `<= 3 mm`.
  - Penetração crítica corpo×solo/aparelho `= 0`.
  - Salto angular máximo de pegada entre frames adjacentes `<= 25°`.

---

## 3. Arquitetura Validada (4 Seções)
1. **Malha Única Contínua (`models/human_athletic.glb`) + Pintura Muscular na Malha (`human_rig.js`):**
   - Rig padrão MakeHuman (`root`, `spine01..03`, `clavicle`, `upperarm01/02`, `lowerarm01/02`, `wrist`, `upperleg01/02`, `lowerleg01/02`, `foot`, `toe`), sem materiais/texturas pesadas dependentes de bitmap e sem adereços embutidos.
   - Classificação por `skinIndex`/`skinWeight` + posição anatômica em 10 territórios musculares (`chest`, `back`, `shoulders`, `biceps`, `triceps`, `forearms`, `core`, `posterior_glutes`, `quads`, `calves`), coloridos dinamicamente por *vertex colors*.
2. **Motor Híbrido (`ik_solver.js` + `clips/mocap_clips.json` + `animations.js`):**
   - Clipes leves MIT extraídos do `OpenGym3D` (e mobilidades compatíveis) para movimentos livres onde passam nas 3 barreiras de QA.
   - Solver analítico 2-Bone IK + *pole vectors* calibrados dinamicamente a partir dos ossos da *rest pose* do `.glb` + sistema `pins` para contatos no mundo + `gripMode` por quaternions (`pronated`, `supinated`, `neutral`, `bar_locked`, `cable_pull`, `overhead`).
3. **Equipamentos Cinemáticos Compartilhados (`equipment.js`):**
   - Toda estação expõe `getAnchors(phase)` (assento, encosto, pegadores, barra, polia, rolos, plataformas) e `getColliders()` (volumes sólidos para auditoria de colisão), além de partes móveis sincronizadas (pilha de carga em torres de cabo, trilho 45° no leg press, braços articulados na extensora/flexora/pec deck e assento deslizante no remador).
4. **QA em 3 Barreiras + Par-a-Par 77/77:**
   - Script Node.js sobre o `.glb` real (`77 chaves × 12 fases`) verificando *slip*, colisão corpo×aparelho e estabilidade de punhos.
   - Pranchas visuais WebGL comparadas par-a-par com `free-exercise-db` (Unlicense) / referências ExRx para todas as **77 chaves**.

---

## 4. Decision Log
- **D1 — Formato 3D offline:** Malha humana contínua `.glb` (CC0/MIT) + motor híbrido IK/mocap (descartados `FitGif` fechado/online, `Gym visual` restrito e 77 `.glb` individuais via Blender).
- **D2 — Estilo visual:** Corpo humano atlético contínuo com roupa esportiva neutra e destaque muscular diretamente na malha.
- **D3 — Orçamento de APK:** Aprovado até `150 MB`, mantendo foco em qualidade anatômica com cache de malha única (`~20–30 MB`).
- **D4 — Motor de pose híbrido:** Clipes mocap leves MIT + solver analítico 2-Bone IK com trava de contatos no mundo + `gripMode` por quaternions para punhos/halteres.
- **D5 — Âncoras compartilhadas:** `equipment.js` atua como fonte única de coordenadas de contato e colisão, com partes móveis sincronizadas.
- **D6 — QA matemático + Par-a-Par 77/77:** Auditoria automática (*slip <= 3 mm*, zero colisão, punho estável) + validação visual par-a-par das 77 chaves contra referências públicas online (sem redistribuir imagens terceiras no APK).
- **D7 — Fallback e cache:** Instância única de `HumanRig` em cache na WebView, `pixelRatio <= 1,5`, timeout `8 s` com fallback automático para `ExerciseDualViewIllustration`.
