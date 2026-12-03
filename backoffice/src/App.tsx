import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react';
import { backofficeLogin, getSession, logout, messageOf } from '../../frontoffice/src/api';
import { readAdminView, readAuthorityView, type AdminView, type AuthorityView } from '../../frontoffice/src/navigation';
import { AuthorityHomeScreen } from '../../frontoffice/src/screens/AuthorityHomeScreen';
import { BackofficeUsersScreen } from '../../frontoffice/src/screens/BackofficeUsersScreen';
import { InspectionParametersScreen } from '../../frontoffice/src/screens/InspectionParametersScreen';
import { PeripheralNodesScreen } from '../../frontoffice/src/screens/PeripheralNodesScreen';
import { OfficialsScreen } from '../../frontoffice/src/screens/OfficialsScreen';
import { TruckMark } from '../../frontoffice/src/icons';
import type { Role, Session } from '../../frontoffice/src/types';

const FRONT_URL = import.meta.env.PROD ? '/' : 'http://localhost:5173/';

// Autoridades y administradores. Ciudadanos, funcionarios y choferes usan el frontoffice.
function isBackofficeRole(rol: Role | null): boolean {
  return rol === 'ADMIN' || rol === 'AUTHORITY';
}

function pageTitle(session: Session | null, admin: AdminView, authority: AuthorityView, closed: boolean): string {
  if (!session) {
    return closed ? 'carga.uy - Backoffice - Sesión cerrada' : 'carga.uy - Backoffice';
  }
  if (session.rol === 'ADMIN') {
    if (admin.name === 'parametros') {
      return 'carga.uy - Parámetros';
    }
    if (admin.name === 'nodos') {
      return 'carga.uy - Nodos';
    }
    return admin.name === 'funcionarios' ? 'carga.uy - Funcionarios' : 'carga.uy - Usuarios';
  }
  if (session.rol === 'AUTHORITY') {
    if (authority.name === 'habilitados') {
      return authority.lista === 'vehiculos' ? 'carga.uy - Vehículos habilitados' : 'carga.uy - Empresas habilitadas';
    }
    return 'carga.uy - Reportes';
  }
  return 'carga.uy - Backoffice';
}

export function BackofficeApp() {
  const sessionRef = useRef<Session | null>(null);
  const [session, setSession] = useState<Session | null>(null);
  const [ready, setReady] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [closed, setClosed] = useState(false);
  const [admin, setAdmin] = useState<AdminView>(readAdminView);
  const [authority, setAuthority] = useState<AuthorityView>(readAuthorityView);

  function syncHash() {
    setAdmin(readAdminView());
    setAuthority(readAuthorityView());
  }

  useEffect(() => {
    const onHash = () => syncHash();
    window.addEventListener('hashchange', onHash);
    return () => window.removeEventListener('hashchange', onHash);
  }, []);

  useEffect(() => {
    let active = true;
    getSession()
      .then((next) => {
        if (active) {
          applySession(next);
        }
      })
      .catch((err: unknown) => {
        if (active && !sessionRef.current) {
          setError(messageOf(err, 'No se pudo comprobar la sesión.'));
        }
      })
      .finally(() => {
        if (active) {
          setReady(true);
        }
      });
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    document.title = pageTitle(session, admin, authority, closed);
  }, [session, admin, authority, closed]);

  function applySession(next: Session | null) {
    sessionRef.current = next;
    setSession(next);
  }

  function goHome(rol: Role | null) {
    if (rol === 'ADMIN') {
      window.location.hash = '#/usuarios';
    } else if (rol === 'AUTHORITY') {
      window.location.hash = '#/reportes';
    }
  }

  async function signIn(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
    const username = String(data.get('username') ?? '').trim();
    const password = String(data.get('password') ?? '');
    const passwordInput = form.elements.namedItem('password');
    if (passwordInput instanceof HTMLInputElement) {
      passwordInput.value = '';
    }
    setError(null);
    setClosed(false);
    try {
      const next = await backofficeLogin(username, password);
      applySession(next);
      goHome(next.rol);
    } catch (err) {
      applySession(null);
      setError(messageOf(err, 'No se pudo iniciar sesión.'));
    }
  }

  const signedOut = useCallback((message?: string) => {
    sessionRef.current = null;
    setSession(null);
    setError(message ?? null);
  }, []);

  async function signOut() {
    try {
      await logout();
    } catch {
      setError('No se pudo cerrar la sesión.');
      return;
    }
    signedOut();
    setClosed(true);
    window.history.replaceState(null, '', window.location.pathname + window.location.search);
    syncHash();
  }

  const allowed = session !== null && isBackofficeRole(session.rol);

  return (
    <>
      <header className="topbar">
        <div className="topbar-inner">
        <a className="brand" href="#/usuarios">
          <TruckMark />
          carga.uy
        </a>
        {session && (
        <nav>
          {session.rol === 'ADMIN' && (
            <>
              <a href="#/usuarios" aria-current={admin.name === 'usuarios' ? 'page' : undefined}>
                Usuarios
              </a>
              <a href="#/funcionarios" aria-current={admin.name === 'funcionarios' ? 'page' : undefined}>
                Funcionarios
              </a>
              <a href="#/parametros" aria-current={admin.name === 'parametros' ? 'page' : undefined}>
                Parámetros
              </a>
              <a href="#/nodos" aria-current={admin.name === 'nodos' ? 'page' : undefined}>
                Nodos
              </a>
            </>
          )}
          {session.rol === 'AUTHORITY' && (
            <>
              <a href="#/reportes" aria-current={authority.name === 'reportes' ? 'page' : undefined}>
                Reportes
              </a>
              <a
                href="#/empresas-habilitadas"
                aria-current={authority.name === 'habilitados' && authority.lista === 'empresas' ? 'page' : undefined}
              >
                Empresas habilitadas
              </a>
              <a
                href="#/vehiculos-habilitados"
                aria-current={authority.name === 'habilitados' && authority.lista === 'vehiculos' ? 'page' : undefined}
              >
                Vehículos habilitados
              </a>
            </>
          )}
        </nav>
        )}
        {session && (
          <div className="session-slot">
            {(session.nombre?.trim() || session.usuarioId) && (
              <span className="session-name">{session.nombre?.trim() || session.usuarioId}</span>
            )}
            <button type="button" className="pill" onClick={() => void signOut()}>
              Cerrar sesión
            </button>
          </div>
        )}
        </div>
      </header>
      <main className={session ? undefined : 'login-main'}>
        {!ready && !session && <p>Cargando…</p>}
        {ready && !session && (
          <section className="login-card">
            {closed && (
              <>
                <h2>Sesión cerrada</h2>
                <p>Volvé a ingresar.</p>
              </>
            )}
            <h2>Acceso interno</h2>
            <p className="muted">Autoridades y administradores.</p>
            <form onSubmit={(event) => void signIn(event)}>
              <label>
                Usuario
                <input name="username" autoComplete="username" required />
              </label>
              <label>
                Contraseña
                <input name="password" type="password" autoComplete="current-password" required />
              </label>
              <button type="submit">Ingresar</button>
            </form>
            {error && <p className="error">{error}</p>}
          </section>
        )}
        {session && !allowed && (
          <section>
            <h2>Esta sesión es del frontoffice</h2>
            <p>El backoffice es solo para autoridades y administradores.</p>
            <p>
              <a href={FRONT_URL}>Ir al frontoffice</a>
            </p>
          </section>
        )}
        {session?.rol === 'ADMIN' && admin.name === 'usuarios' && <BackofficeUsersScreen onSignedOut={signedOut} />}
        {session?.rol === 'ADMIN' && admin.name === 'funcionarios' && <OfficialsScreen onSignedOut={signedOut} />}
        {session?.rol === 'ADMIN' && admin.name === 'parametros' && (
          <InspectionParametersScreen onSignedOut={signedOut} />
        )}
        {session?.rol === 'ADMIN' && admin.name === 'nodos' && <PeripheralNodesScreen onSignedOut={signedOut} />}
        {session?.rol === 'AUTHORITY' && (
          <AuthorityHomeScreen
            onSignedOut={signedOut}
            section={authority.name}
            lista={authority.name === 'habilitados' ? authority.lista : 'empresas'}
          />
        )}
      </main>
      <footer className="site-footer">
        <div className="site-footer-inner">
          <strong>carga.uy</strong>
        </div>
      </footer>
    </>
  );
}
