import { Eye, EyeOff, KeyRound, LogIn, Mail, UserPlus } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import type { SupabaseAuthClient } from '../../data/remote/supabaseAuthClient';
import type { AuthSessionRecord } from '../../domain/models';

interface AuthScreenProps {
  authClient: SupabaseAuthClient;
  onAuthenticated: (session: AuthSessionRecord) => void;
}

type AuthMode = 'login' | 'signup' | 'recover';

export function AuthScreen({ authClient, onAuthenticated }: AuthScreenProps) {
  const [mode, setMode] = useState<AuthMode>('login');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [displayName, setDisplayName] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setInfo(null);

    const cleanEmail = email.trim();
    if (!cleanEmail || !cleanEmail.includes('@')) {
      setError('Informe um e-mail válido.');
      return;
    }

    setLoading(true);
    try {
      if (mode === 'login') {
        if (password.length < 6) {
          setError('A senha precisa ter ao menos 6 caracteres.');
          return;
        }
        const res = await authClient.signIn(cleanEmail, password);
        if (!res.ok) {
          setError(res.message);
          return;
        }
        onAuthenticated(res.data);
      } else if (mode === 'signup') {
        if (!displayName.trim()) {
          setError('Informe como você quer aparecer para seus amigos.');
          return;
        }
        if (password.length < 6) {
          setError('A senha precisa ter ao menos 6 caracteres.');
          return;
        }
        const res = await authClient.signUp(cleanEmail, password, displayName.trim());
        if (!res.ok) {
          setError(res.message);
          return;
        }
        if (res.data.requiresEmailConfirmation) {
          setInfo('Conta criada! Verifique seu e-mail para confirmar o cadastro e depois faça login.');
          setMode('login');
          return;
        }
        onAuthenticated(res.data.session);
      } else {
        const res = await authClient.sendPasswordRecovery(cleanEmail);
        if (!res.ok) {
          setError(res.message);
          return;
        }
        setInfo('Enviamos um link de recuperação para o seu e-mail.');
      }
    } finally {
      setLoading(false);
    }
  };

  const handleResend = async () => {
    setError(null);
    setInfo(null);
    if (!email.trim()) {
      setError('Digite seu e-mail acima para reenviar a confirmação.');
      return;
    }
    setLoading(true);
    try {
      const res = await authClient.resendConfirmation(email.trim());
      if (!res.ok) setError(res.message);
      else setInfo('E-mail de confirmação reenviado.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div
      style={{
        minHeight: '100dvh',
        background: 'var(--bg)',
        padding: 'calc(var(--safe-top) + 28px) 18px calc(var(--safe-bottom) + 28px)',
        display: 'flex',
        flexDirection: 'column',
        justifyContent: 'center',
        alignItems: 'center',
      }}
    >
      <div className="stack-lg" style={{ width: '100%', maxWidth: 420 }}>
        <div className="stack-sm" style={{ alignItems: 'center', textAlign: 'center' }}>
          <img
            src="/icons/icon-192.png"
            alt="Abacatudo Fit"
            width={88}
            height={88}
            style={{ borderRadius: 24, boxShadow: 'var(--shadow-card)' }}
          />
          <h1 style={{ margin: '6px 0 0', fontSize: 26, fontWeight: 900, letterSpacing: '-0.03em' }}>
            Abacatudo Fit
          </h1>
          <p className="muted small" style={{ margin: 0 }}>
            Sua conta sincroniza treinos, evolução corporal e grupos com o Android e o Abacatudo Receitas.
          </p>
        </div>

        <div className="card stack-md">
          <div className="segmented" role="tablist" aria-label="Modo de acesso">
            <button
              type="button"
              role="tab"
              aria-selected={mode === 'login'}
              className={mode === 'login' ? 'active' : ''}
              onClick={() => {
                setMode('login');
                setError(null);
                setInfo(null);
              }}
            >
              Entrar
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={mode === 'signup'}
              className={mode === 'signup' ? 'active' : ''}
              onClick={() => {
                setMode('signup');
                setError(null);
                setInfo(null);
              }}
            >
              Criar conta
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={mode === 'recover'}
              className={mode === 'recover' ? 'active' : ''}
              onClick={() => {
                setMode('recover');
                setError(null);
                setInfo(null);
              }}
            >
              Recuperar
            </button>
          </div>

          <form onSubmit={handleSubmit} className="stack-md">
            {mode === 'signup' && (
              <div className="field">
                <label htmlFor="auth-display-name">Nome de exibição</label>
                <input
                  id="auth-display-name"
                  className="input"
                  type="text"
                  autoComplete="name"
                  placeholder="Como aparece para os amigos"
                  value={displayName}
                  onChange={(e) => setDisplayName(e.target.value)}
                />
              </div>
            )}

            <div className="field">
              <label htmlFor="auth-email">E-mail</label>
              <input
                id="auth-email"
                className="input"
                type="email"
                autoComplete="email"
                inputMode="email"
                placeholder="voce@exemplo.com"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
              />
            </div>

            {mode !== 'recover' && (
              <div className="field">
                <label htmlFor="auth-password">Senha</label>
                <div style={{ position: 'relative' }}>
                  <input
                    id="auth-password"
                    className="input"
                    type={showPassword ? 'text' : 'password'}
                    autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
                    placeholder="Mínimo 6 caracteres"
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    style={{ paddingRight: 48 }}
                  />
                  <button
                    type="button"
                    className="icon-btn"
                    onClick={() => setShowPassword((v) => !v)}
                    aria-label={showPassword ? 'Ocultar senha' : 'Mostrar senha'}
                    style={{ position: 'absolute', right: 0, top: 0 }}
                  >
                    {showPassword ? <EyeOff size={18} /> : <Eye size={18} />}
                  </button>
                </div>
              </div>
            )}

            {error && (
              <div className="alert-box error" role="alert">
                {error}
              </div>
            )}
            {info && (
              <div className="alert-box success" role="status">
                {info}
              </div>
            )}

            <button type="submit" className="btn btn-primary btn-full" disabled={loading}>
              {mode === 'login' && <LogIn size={18} />}
              {mode === 'signup' && <UserPlus size={18} />}
              {mode === 'recover' && <KeyRound size={18} />}
              <span>
                {loading
                  ? 'Aguarde...'
                  : mode === 'login'
                    ? 'Entrar no Abacatudo Fit'
                    : mode === 'signup'
                      ? 'Criar conta'
                      : 'Enviar link de recuperação'}
              </span>
            </button>
          </form>

          {mode === 'login' && (
            <button
              type="button"
              className="btn btn-outline btn-sm btn-full"
              disabled={loading}
              onClick={handleResend}
            >
              <Mail size={16} />
              <span>Reenviar e-mail de confirmação</span>
            </button>
          )}
        </div>

        <p className="tiny muted" style={{ textAlign: 'center', margin: 0 }}>
          Seu login fica salvo neste iPhone mesmo sem sinal na academia. Só desconecta se você escolher sair ou trocar de conta.
        </p>
      </div>
    </div>
  );
}
