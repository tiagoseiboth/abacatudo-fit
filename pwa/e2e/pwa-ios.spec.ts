import { expect, test, type Page } from '@playwright/test';

const TINY_PNG_BASE64 =
  'iVBORw0KGgoAAAANSUhEUgAAAAIAAAACCAIAAAD91JpzAAAAEklEQVR42mP8z8AARAwMDEwAAAwAAf4D8e4AAAAASUVORK5CYII=';

async function mockSupabase(page: Page) {
  await page.route('https://wjcankdbbbmjggttctsa.supabase.co/**', async (route) => {
    const url = route.request().url();
    const method = route.request().method();

    if (url.includes('/auth/v1/token?grant_type=password')) {
      return route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          access_token: 'mock-access-token',
          refresh_token: 'mock-refresh-token',
          expires_in: 3600,
          expires_at: Math.floor(Date.now() / 1000) + 3600,
          user: {
            id: 'user-ios-test',
            email: 'atleta@abacatudo.fit',
            user_metadata: { display_name: 'Atleta iOS' },
          },
        }),
      });
    }

    if (url.includes('/auth/v1/logout')) {
      return route.fulfill({ status: 204, body: '' });
    }

    if (url.includes('/rest/v1/fit_user_backups')) {
      return route.fulfill({ status: 200, contentType: 'application/json', body: '[]' });
    }

    if (url.includes('/rest/v1/rpc/upsert_fit_user_backup_manifest')) {
      return route.fulfill({ status: 200, contentType: 'application/json', body: '{}' });
    }

    if (url.includes('/storage/v1/object/fit-user-backups/')) {
      if (method === 'GET') return route.fulfill({ status: 404, body: '' });
      return route.fulfill({ status: 200, contentType: 'application/json', body: '{"Key":"ok"}' });
    }

    if (url.includes('/rest/v1/rpc/ensure_my_profile')) {
      return route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          user_id: 'user-ios-test',
          display_name: 'Atleta iOS',
          avatar_url: null,
          activity_status: '',
          invite_code: 'ABACA123',
          share_results_enabled: true,
          share_calories: true,
          share_macros: true,
          share_water: true,
          share_body_metrics: false,
          share_activity_status: true,
          share_meals: true,
          last_active_at: new Date().toISOString(),
          updated_at: new Date().toISOString(),
        }),
      });
    }

    if (url.includes('/rest/v1/groups')) {
      return route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify([
          {
            id: 'grp-1',
            name: 'Time Abacatudo',
            description: 'Grupo compartilhado',
            icon_key: 'avocado',
            image_url: null,
            invite_code: 'TIME99',
            is_private: true,
            created_by: 'user-ios-test',
            created_at: new Date().toISOString(),
            updated_at: new Date().toISOString(),
          },
        ]),
      });
    }

    if (url.includes('/rest/v1/group_members')) {
      return route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify([
          { group_id: 'grp-1', user_id: 'user-ios-test', role: 'owner', joined_at: new Date().toISOString() },
        ]),
      });
    }

    if (url.includes('/rest/v1/social_profiles')) {
      return route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify([
          {
            user_id: 'user-ios-test',
            display_name: 'Atleta iOS',
            avatar_url: null,
            activity_status: '',
            invite_code: 'ABACA123',
            share_results_enabled: true,
            share_calories: true,
            share_macros: true,
            share_water: true,
            share_body_metrics: false,
            share_activity_status: true,
            share_meals: true,
            last_active_at: new Date().toISOString(),
            updated_at: new Date().toISOString(),
          },
        ]),
      });
    }

    if (url.includes('/rest/v1/shared_results')) {
      return route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify([
          {
            user_id: 'user-ios-test',
            result_date: '2026-12-21',
            kcal_consumed: 2150,
            calorie_goal: 2300,
            calorie_goal_met: true,
            protein_consumed_g: 155,
            protein_goal_g: 160,
            carbs_consumed_g: 220,
            fat_consumed_g: 68,
            water_consumed_ml: 2800,
            water_goal_ml: 3000,
            meal_entry_count: 4,
            adherence_percent: 92,
            goals_met_count: 2,
            goals_evaluated_count: 3,
            meals_json: [{ meal_type: 'LUNCH', title: 'Frango com arroz', kcal: 620 }],
            updated_at: new Date().toISOString(),
          },
        ]),
      });
    }

    return route.fulfill({ status: 200, contentType: 'application/json', body: '[]' });
  });
}

test('fluxo completo PWA iOS (390×844): Auth, 5 abas, 3D viewer, treino+timer, fotos e offline', async ({
  page,
  context,
}) => {
  const errors: string[] = [];
  page.on('pageerror', (err) => errors.push(`pageerror: ${err.message}`));
  page.on('console', (msg) => {
    if (msg.type() === 'error') {
      const text = msg.text();
      const locUrl = msg.location()?.url ?? '';
      // Ignora apenas erros de WebSocket realtime mockado e o 503 intencional da rota de IA
      const isExpectedAiFallback =
        locUrl.includes('/api/ai/generate-workout') && text.includes('503');
      if (!text.includes('realtime/v1/websocket') && !text.includes('WebSocket') && !isExpectedAiFallback) {
        errors.push(`console.error: ${text}`);
      }
    }
  });

  await mockSupabase(page);
  await page.route('**/api/ai/generate-workout', async (route) =>
    route.fulfill({
      status: 503,
      contentType: 'application/json',
      body: JSON.stringify({ error: 'AI_NOT_CONFIGURED', fallback: 'offline' }),
    }),
  );
  await page.goto('/');

  // 1) Auth obrigatória bloqueia o acesso inicial
  await expect(page.getByRole('button', { name: 'Entrar no Abacatudo Fit' })).toBeVisible();
  await page.getByLabel('E-mail').fill('atleta@abacatudo.fit');
  await page.getByLabel('Senha', { exact: true }).fill('12345678');
  await page.getByRole('button', { name: 'Entrar no Abacatudo Fit' }).click();

  await expect(page.getByRole('heading', { name: 'Treinar' })).toBeVisible();

  // Sem overflow horizontal em 390px
  const checkNoHorizontalOverflow = async () => {
    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth > window.innerWidth + 1,
    );
    expect(overflow).toBe(false);
  };
  await checkNoHorizontalOverflow();

  // 2) Aba Exercícios + abrir/desmontar visualizador 3D sem erros
  await page.getByRole('navigation', { name: 'Navegação principal' }).getByRole('button', { name: 'Exercícios' }).click();
  await expect(page.getByPlaceholder(/Buscar nos 121 exercícios/i)).toBeVisible();
  await checkNoHorizontalOverflow();

  await page.getByPlaceholder(/Buscar nos 121 exercícios/i).fill('Supino reto com barra');
  await page.getByRole('button', { name: 'Favoritar Supino reto com barra' }).click();
  await page.getByRole('button', { name: /Favoritos \(1\)/i }).click();
  await expect(page.getByRole('button', { name: /^Supino reto com barra/i })).toBeVisible();
  await page.getByRole('button', { name: /Todos \(/i }).click();
  await page.getByRole('button', { name: /^Supino reto com barra/i }).click();
  const iframe = page.locator('iframe[src="/viewer3d/index.html"]');
  await expect(iframe).toBeVisible();
  await expect(page.getByText('Carregando modelo 3D...')).toBeHidden({ timeout: 15_000 });
  await page.getByRole('button', { name: 'Fechar' }).click();
  await expect(iframe).toHaveCount(0);

  // 3) Aba Treinar: resumo semanal, duplicar ficha, wizard inteligente offline fallback, importar ficha + QoL no treino ativo
  await page.getByRole('navigation', { name: 'Navegação principal' }).getByRole('button', { name: 'Treinar' }).click();
  await expect(page.getByText(/Meta semanal:/i)).toBeVisible();
  await page.getByRole('button', { name: 'Fichas prontas' }).click();
  await page.getByRole('button', { name: 'Usar' }).first().click();
  await expect(page.getByText('Treino A — Peito, Ombros e Tríceps', { exact: true }).first()).toBeVisible();

  // Duplicar ficha
  await page.getByRole('button', { name: 'Duplicar ficha' }).first().click();
  await expect(page.getByText(/\(cópia\)/i).first()).toBeVisible();

  // Gerar ficha inteligente (API mockada com 503 -> fallback offline)
  await page.getByRole('button', { name: 'Gerar ficha inteligente' }).click();
  await page.getByRole('button', { name: 'Gerar divisão recomendada' }).click();
  await expect(page.getByText(/modo offline inteligente/i)).toBeVisible();
  await page.getByRole('button', { name: /Salvar 3 ficha\(s\)/i }).click();
  await expect(page.getByRole('dialog', { name: 'Gerar ficha inteligente' })).toHaveCount(0);

  // Importar ficha via .abafit-treino.json
  const importJsonPayload = JSON.stringify({
    schemaVersion: 1,
    app: 'abacatudo_fit',
    name: 'Ficha E2E Importada',
    description: 'Teste round-trip JSON',
    defaultCategory: 'strength',
    exercises: [
      {
        slug: 'supino_reto_barra',
        name: 'Supino reto com barra',
        primaryMuscle: 'chest',
        equipment: 'Barra e banco reto',
        trackingType: 'weight_reps',
        targetSetsCount: 3,
        targetRepsLabel: '8-12',
        restSec: 90,
      },
    ],
  });
  await page.locator('input[type="file"][accept*="json"]').setInputFiles({
    name: 'ficha_e2e.abafit-treino.json',
    mimeType: 'application/json',
    buffer: Buffer.from(importJsonPayload, 'utf8'),
  });
  await expect(page.getByText('Ficha E2E Importada', { exact: true })).toBeVisible();

  await page.getByRole('button', { name: 'Iniciar' }).first().click();
  await expect(page.getByRole('button', { name: 'Concluir' })).toBeVisible();

  // QoL no treino ativo: +/- carga, Calculadora de anilhas, Trocar exercício
  const weightInput1 = page.getByLabel('Carga kg série 1').first();
  const repsInput1 = page.getByLabel('Repetições série 1').first();
  await weightInput1.fill('60');
  await repsInput1.fill('10');
  await page.getByRole('button', { name: /Aumentar 2[,.]5 kg/i }).first().click();
  await expect(weightInput1).toHaveValue('62.5');

  await page.getByRole('button', { name: /Anilhas/i }).first().click();
  await expect(page.getByRole('dialog', { name: 'Calculadora de anilhas' })).toBeVisible();
  await page.getByRole('dialog', { name: 'Calculadora de anilhas' }).getByRole('button', { name: 'Fechar' }).click();

  await page.getByRole('button', { name: 'Trocar' }).first().click();
  const swapDialog = page.getByRole('dialog', { name: 'Trocar exercício' });
  await expect(swapDialog).toBeVisible();
  await swapDialog.getByRole('switch').click();
  await swapDialog.locator('button.card').first().click();
  await expect(swapDialog).toHaveCount(0);

  // Transição offline -> continua operando sem deslogar
  await context.setOffline(true);
  await page.evaluate(() => window.dispatchEvent(new Event('offline')));
  await page.getByLabel('Marcar série concluída').first().click();
  await expect(page.getByRole('timer')).toBeVisible();
  await page.getByRole('button', { name: '+30s' }).click();
  await page.getByRole('button', { name: 'Pular' }).click();
  await expect(page.getByRole('timer')).toHaveCount(0);

  // + Aquecimento e Remover última + banner Desfazer
  await page.getByRole('button', { name: '+ Aquecimento' }).first().click();
  await page.getByRole('button', { name: 'Remover última' }).first().click();
  await expect(page.getByRole('button', { name: 'Desfazer' })).toBeVisible();

  await context.setOffline(false);
  await page.evaluate(() => window.dispatchEvent(new Event('online')));
  await page.getByRole('button', { name: 'Concluir' }).click();
  await page.getByRole('button', { name: 'Finalizar e salvar' }).click();
  await expect(page.getByRole('heading', { name: 'Treinar' })).toBeVisible();

  // 4) Aba Evolução: músculos na semana, PR -> modal de evolução, fotos full-screen e comparação lado a lado
  await page.getByRole('navigation', { name: 'Navegação principal' }).getByRole('button', { name: 'Evolução' }).click();
  await checkNoHorizontalOverflow();
  await expect(page.getByText('Treino A — Peito, Ombros e Tríceps', { exact: true }).first()).toBeVisible();
  await expect(page.getByText('Músculos na semana (últimos 7 dias)')).toBeVisible();
  await expect(page.getByText(/Melhor série:/i).first()).toBeVisible();
  await page.getByText(/Melhor série:/i).first().click();
  const prDialog = page.getByRole('dialog');
  await expect(prDialog).toBeVisible();
  await prDialog.getByRole('button', { name: 'Fechar' }).click();

  await page.getByRole('tab', { name: 'Fotos' }).click();
  const fileBuf = Buffer.from(TINY_PNG_BASE64, 'base64');
  const fileInput = page.locator('input[type="file"][accept="image/*"]');
  await fileInput.setInputFiles({ name: 'foto1.png', mimeType: 'image/png', buffer: fileBuf });
  await expect(page.getByRole('img', { name: /Progresso/i })).toHaveCount(1);
  await fileInput.setInputFiles({ name: 'foto2.png', mimeType: 'image/png', buffer: fileBuf });
  await expect(page.getByRole('img', { name: /Progresso/i })).toHaveCount(2);

  // Tela cheia
  await page.getByRole('img', { name: /Progresso/i }).first().click();
  await expect(page.getByRole('dialog', { name: 'Foto de progresso em tela cheia' })).toBeVisible();
  await page.getByRole('button', { name: 'Fechar' }).click();

  // Comparação lado a lado
  await page.getByRole('button', { name: 'Comparar' }).click();
  await page.getByRole('img', { name: /Progresso/i }).nth(0).click();
  await page.getByRole('img', { name: /Progresso/i }).nth(1).click();
  await page.getByRole('button', { name: 'Abrir comparação lado a lado' }).click();
  await expect(page.getByRole('dialog', { name: 'Comparar fotos lado a lado' })).toBeVisible();
  await page.getByRole('button', { name: 'Fechar' }).click();

  // 5) Aba Amigos (compartilhada com Abacatudo Receitas)
  await page.getByRole('navigation', { name: 'Navegação principal' }).getByRole('button', { name: 'Amigos' }).click();
  await checkNoHorizontalOverflow();
  await expect(page.getByText('Time Abacatudo').first()).toBeVisible();
  await expect(page.getByText(/Frango com arroz/i)).toBeVisible();

  // 6) Aba Perfil + preferências QoL + Backup em nuvem permanente
  await page.getByRole('navigation', { name: 'Navegação principal' }).getByRole('button', { name: 'Perfil' }).click();
  await checkNoHorizontalOverflow();
  await expect(page.getByText('Manter tela acesa durante o treino')).toBeVisible();
  await expect(page.getByText('Passo rápido de carga (+/-)')).toBeVisible();
  await expect(page.getByRole('button', { name: '2,5 kg', exact: true })).toBeVisible();
  await expect(page.getByRole('button', { name: '5 kg', exact: true })).toBeVisible();
  await page.getByRole('button', { name: /Backup em nuvem/i }).click();
  await expect(page.getByText('Sempre ativo')).toBeVisible();

  expect(errors).toEqual([]);
});
