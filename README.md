# Abacatudo Fit

Aplicativo Android nativo (Kotlin, Jetpack Compose, Material 3) 100% offline-first para treinos de academia, registro de séries/repetições/cargas/RPE/bi-sets, timer de descanso em segundo plano, catálogo ilustrado em 2 pontos de vista (incluindo Alongamento & Mobilidade), acompanhamento corporal, backup completo `.zip` e integração opcional com os grupos privados estilo GymRats do **Abacatudo Receitas**.

## Recursos principais

- **Treinos e fichas:** criação/edição de fichas, treino livre, tipos de série (`Aq`, trabalho, `D` drop-set, `F` falha), bi-sets/supersets, exercícios por tempo/distância e esforço percebido (`RPE`/`RIR`).
- **Timer de descanso em segundo plano:** notificação na tela bloqueada com `-15s`, `+30s` e `Pular`.
- **Catálogo em `pt-BR`:** ~120 exercícios com ilustrações vetoriais em 2 vistas complementares, mapa muscular (frente/costas), instruções e anexo de mídia local ou link externo.
- **Evolução e Corpo:** histórico de sessões, PRs, peso corporal, medidas e fotos de progresso com comparação lado a lado.
- **Backup e Compartilhamento:** fichas individuais em `.abafit-treino.json`/texto, backup completo local `.zip` e backup incremental na nuvem no Supabase (automático no Wi-Fi ao abrir/concluir treino quando autenticado + manual).
- **Autoatualização:** verificação automática via `update.json` nos Releases do GitHub com validação SHA-256.
