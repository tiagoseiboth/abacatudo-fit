import { Dumbbell, ListChecks, TrendingUp, User, Users, WifiOff } from 'lucide-react';
import type { ReactNode } from 'react';
import { IosInstallBanner } from './IosInstallBanner';
import { APP_TABS, type AppTab } from './navigation';

interface AppShellProps {
  activeTab: AppTab;
  onSelectTab: (tab: AppTab) => void;
  title: string;
  headerRight?: ReactNode;
  unreadCount?: number;
  isOnline: boolean;
  children: ReactNode;
}

function TabIcon({ id }: { id: AppTab }) {
  switch (id) {
    case 'treinar':
      return <Dumbbell size={20} />;
    case 'exercicios':
      return <ListChecks size={20} />;
    case 'evolucao':
      return <TrendingUp size={20} />;
    case 'amigos':
      return <Users size={20} />;
    case 'perfil':
      return <User size={20} />;
  }
}

export function AppShell({
  activeTab,
  onSelectTab,
  title,
  headerRight,
  unreadCount = 0,
  isOnline,
  children,
}: AppShellProps) {
  return (
    <div className="app-shell">
      <header className="app-topbar">
        <h1 className="app-topbar-title">
          <img
            src="/icons/apple-touch-icon.png"
            alt=""
            width={26}
            height={26}
            style={{ borderRadius: 7, objectFit: 'cover', flexShrink: 0 }}
          />
          <span>{title}</span>
        </h1>
        {headerRight}
      </header>

      {!isOnline && (
        <div className="offline-banner" role="status">
          <WifiOff size={14} />
          <span>Sem internet — seu treino continua salvo neste aparelho</span>
        </div>
      )}

      <IosInstallBanner />

      <main className="app-content">{children}</main>

      <nav className="bottom-nav" aria-label="Navegação principal">
        {APP_TABS.map((tab) => {
          const isActive = tab.id === activeTab;
          return (
            <button
              key={tab.id}
              type="button"
              className={`bottom-nav-item${isActive ? ' active' : ''}`}
              aria-current={isActive ? 'page' : undefined}
              onClick={() => onSelectTab(tab.id)}
            >
              <span className="bottom-nav-pill">
                <TabIcon id={tab.id} />
                {tab.id === 'amigos' && unreadCount > 0 && (
                  <span className="nav-badge" aria-label={`${unreadCount} notificações não lidas`}>
                    {unreadCount > 99 ? '99+' : unreadCount}
                  </span>
                )}
              </span>
              <span>{tab.label}</span>
            </button>
          );
        })}
      </nav>
    </div>
  );
}
