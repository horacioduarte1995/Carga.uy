import { useCallback, useEffect, useRef, useState } from 'react';
import { detectRole, devLogin, logout, messageOf } from './api';
import { DriverScreen } from './screens/DriverScreen';
import { OfficialCaseScreen } from './screens/OfficialCaseScreen';
import { OfficialInboxScreen } from './screens/OfficialInboxScreen';
import { OfficialRouteScreen } from './screens/OfficialRouteScreen';
import { VehiclesScreen } from './screens/VehiclesScreen';
import type { DevProfile, Session } from './types';

const WAYBILL_ID = /^[1-9]\d*$/;
const SESSION_KEY = 'carga.session';

function readStoredSession(): Session | null {
  const raw = sessionStorage.getItem(SESSION_KEY);
  if (!raw) {
    return null;
  }
  try {
    const value = JSON.parse(raw) as Session;
    if (value.rol === 'CITIZEN' || value.rol === 'DRIVER' || value.rol === 'OFFICIAL') {
      return value;
    }
  } catch {
    sessionStorage.removeItem(SESSION_KEY);
  }
  return null;
}

type OfficialView =
  | { name: 'ruta'; waybillId: string | null }
  | { name: 'bandeja' }
  | { name: 'caso'; id: number };

function readOfficialView(): OfficialView {
  const raw = window.location.hash.replace(/^#/, '');
  const [path, query = ''] = raw.split('?');
  const parts = path.split('/').filter(Boolean);
  if (parts[0] === 'bandeja') {
    return { name: 'bandeja' };
  }
  if (parts[0] === 'caso' && parts[1] && WAYBILL_ID.test(parts[1])) {
    return { name: 'caso', id: Number(parts[1]) };
  }
  const waybillId = new URLSearchParams(query).get('waybillId');
  return {
    name: 'ruta',
    waybillId: waybillId && WAYBILL_ID.test(waybillId) ? waybillId : null,
  };
}

function subtitle(session: Session): string {
  const who = session.usuarioId ? ` — ${session.usuarioId}` : '';
  if (session.rol === 'OFFICIAL') {
    return `Frontoffice de funcionario${who}`;
  }
  if (session.rol === 'DRIVER') {
    return `Componente móvil (poc)${who}`;
  }
  return 'Frontoffice de empresa — vehículos';
}

export function App() {
  const sessionRef = useRef<Session | null>(null);
  const [session, setSession] = useState<Session | null>(null);
  const [ready, setReady] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [view, setView] = useState<OfficialView>(readOfficialView);

  useEffect(() => {
    const onHash = () => setView(readOfficialView());
    window.addEventListener('hashchange', onHash);
    return () => window.removeEventListener('hashchange', onHash);
  }, []);

  useEffect(() => {
    let active = true;
    detectRole()
      .then((rol) => {
        if (!active || sessionRef.current) {
          return;
        }
        if (!rol) {
          sessionStorage.removeItem(SESSION_KEY);
          return;
        }
        const stored = readStoredSession();
        const restored: Session =
          stored?.rol === rol ? stored : { usuarioId: null, rol, empresaId: null };
        sessionRef.current = restored;
        setSession(restored);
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
    if (!session) {
      document.title = 'carga.uy - Iniciar sesión';
      return;
    }
    if (session.rol === 'DRIVER') {
      document.title = 'carga.uy - Chofer';
      return;
    }
    if (session.rol === 'CITIZEN') {
      document.title = 'carga.uy — Vehículos';
      return;
    }
    if (view.name === 'bandeja') {
      document.title = 'carga.uy - Bandeja';
      return;
    }
    if (view.name === 'caso') {
      document.title = 'carga.uy - Resolver caso';
      return;
    }
    document.title = 'carga.uy - Funcionario';
  }, [session, view]);

  function applySession(next: Session | null) {
    sessionRef.current = next;
    setSession(next);
    if (next?.usuarioId) {
      sessionStorage.setItem(SESSION_KEY, JSON.stringify(next));
    } else if (!next) {
      sessionStorage.removeItem(SESSION_KEY);
    }
  }

  async function signIn(perfil: DevProfile) {
    setError(null);
    try {
      const next = await devLogin(perfil);
      applySession(next);
      if (next.rol === 'OFFICIAL' && !window.location.hash.startsWith('#/')) {
        window.location.hash = '#/ruta';
      }
      if (next.rol !== 'OFFICIAL') {
        window.history.replaceState(null, '', window.location.pathname + window.location.search);
        setView(readOfficialView());
      }
    } catch (err) {
      applySession(null);
      setError(messageOf(err, 'No se pudo iniciar sesión.'));
    }
  }

  const signedOut = useCallback((message?: string) => {
    sessionRef.current = null;
    setSession(null);
    sessionStorage.removeItem(SESSION_KEY);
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
    window.history.replaceState(null, '', window.location.pathname + window.location.search);
    setView(readOfficialView());
  }

  return (
    <>
      <header>
        <h1>carga.uy</h1>
        <p className="muted">{session ? subtitle(session) : 'Frontoffice'}</p>
      </header>
      {session && (
        <nav>
          {session.rol === 'OFFICIAL' && (
            <>
              <a href="#/ruta" aria-current={view.name === 'ruta' ? 'page' : undefined}>
                Ruta del viaje
              </a>
              <a href="#/bandeja" aria-current={view.name === 'bandeja' ? 'page' : undefined}>
                Bandeja
              </a>
            </>
          )}
          <button type="button" onClick={() => void signOut()}>
            Cerrar sesión
          </button>
        </nav>
      )}
      <main>
        {!ready && !session && <p>Cargando…</p>}
        {ready && !session && (
          <section>
            <h2>Ingresar</h2>
            <p>El acceso de producción es con gub.uy. En desarrollo se puede entrar con un perfil de prueba.</p>
            <button type="button" onClick={() => void signIn('ciudadano-a')}>
              Ciudadano empresa A
            </button>
            <button type="button" onClick={() => void signIn('ciudadano-b')}>
              Ciudadano empresa B
            </button>
            <button type="button" onClick={() => void signIn('funcionario')}>
              Funcionario
            </button>
            <button type="button" onClick={() => void signIn('chofer')}>
              Chofer
            </button>
            {error && <p className="error">{error}</p>}
          </section>
        )}
        {session?.rol === 'CITIZEN' && <VehiclesScreen onSignedOut={signedOut} />}
        {session?.rol === 'DRIVER' && <DriverScreen />}
        {session?.rol === 'OFFICIAL' && view.name === 'ruta' && (
          <OfficialRouteScreen waybillId={view.waybillId} onSignedOut={signedOut} />
        )}
        {session?.rol === 'OFFICIAL' && view.name === 'bandeja' && <OfficialInboxScreen onSignedOut={signedOut} />}
        {session?.rol === 'OFFICIAL' && view.name === 'caso' && (
          <OfficialCaseScreen caseId={view.id} onSignedOut={signedOut} />
        )}
      </main>
    </>
  );
}
