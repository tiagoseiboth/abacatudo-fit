export type AppTab = 'treinar' | 'exercicios' | 'evolucao' | 'amigos' | 'perfil';

export interface NavTabDef {
  id: AppTab;
  label: string;
}

export const APP_TABS: NavTabDef[] = [
  { id: 'treinar', label: 'Treinar' },
  { id: 'exercicios', label: 'Exercícios' },
  { id: 'evolucao', label: 'Evolução' },
  { id: 'amigos', label: 'Amigos' },
  { id: 'perfil', label: 'Perfil' },
];
