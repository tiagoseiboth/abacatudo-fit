import fs from 'node:fs';
import path from 'node:path';
import { describe, expect, it } from 'vitest';

const pwaRoot = path.resolve(__dirname, '..');

describe('sync-shared-assets', () => {
  it('extrai exatamente 121 exercícios únicos e válidos do catálogo Kotlin', () => {
    const catalogPath = path.join(pwaRoot, 'src/data/catalogSeed.json');
    expect(fs.existsSync(catalogPath)).toBe(true);
    const items = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    expect(Array.isArray(items)).toBe(true);
    expect(items).toHaveLength(121);

    const slugs = new Set<string>();
    for (const ex of items) {
      expect(ex.id).toBe(`seed_${ex.slug}`);
      expect(typeof ex.name).toBe('string');
      expect(ex.name.length).toBeGreaterThan(2);
      expect(typeof ex.primaryMuscle).toBe('string');
      expect(Array.isArray(ex.secondaryMuscles)).toBe(true);
      expect(typeof ex.instructionsText).toBe('string');
      expect(ex.instructionsText.length).toBeGreaterThan(5);
      expect(slugs.has(ex.slug)).toBe(false);
      slugs.add(ex.slug);
    }
  });

  it('copia viewer3d com index.html e human_athletic.glb', () => {
    expect(fs.existsSync(path.join(pwaRoot, 'public/viewer3d/index.html'))).toBe(true);
    expect(fs.existsSync(path.join(pwaRoot, 'public/viewer3d/models/human_athletic.glb'))).toBe(true);
    expect(fs.existsSync(path.join(pwaRoot, 'public/viewer3d/viewer.js'))).toBe(true);
  });

  it('gera os ícones PNG obrigatórios para iOS standalone', () => {
    for (const file of ['apple-touch-icon.png', 'icon-192.png', 'icon-512.png', 'icon-512-maskable.png']) {
      const iconPath = path.join(pwaRoot, 'public/icons', file);
      expect(fs.existsSync(iconPath)).toBe(true);
      expect(fs.statSync(iconPath).size).toBeGreaterThan(500);
    }
  });
});
