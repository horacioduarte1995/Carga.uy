import { useCallback, useEffect, useRef, useState } from 'react';
import { devLogin, getSession, logout, messageOf } from './api';
import {
  isCitizenHash,
  readCitizenView,
  readOfficialView,
  readPublicView,
  type CitizenView,
  type OfficialView,
  type PublicView,
} from './navigation';
import { AssignWaybillScreen } from './screens/AssignWaybillScreen';
import { CitizenCaseScreen } from './screens/CitizenCaseScreen';
import { CitizenCasesScreen } from './screens/CitizenCasesScreen';
import { CompanyNoticesScreen } from './screens/CompanyNoticesScreen';
import { CompanyProfileScreen } from './screens/CompanyProfileScreen';
import { DriverScreen } from './screens/DriverScreen';
import { NoCompanyScreen } from './screens/NoCompanyScreen';
import { NewWaybillScreen } from './screens/NewWaybillScreen';
import { OfficialCaseScreen } from './screens/OfficialCaseScreen';
import { OfficialCompaniesScreen } from './screens/OfficialCompaniesScreen';
import { OfficialCompanyScreen } from './screens/OfficialCompanyScreen';
import { OfficialInboxScreen } from './screens/OfficialInboxScreen';
import { OfficialPermitsScreen } from './screens/OfficialPermitsScreen';
import { PublicPermitScreen } from './screens/PublicPermitScreen';
import { PublicStatisticsScreen } from './screens/PublicStatisticsScreen';
import { OfficialRouteScreen } from './screens/OfficialRouteScreen';
import { VehiclesScreen } from './screens/VehiclesScreen';
import { WaybillListScreen } from './screens/WaybillListScreen';
import type { DevProfile, Role, Session } from './types';

const SESSION_KEY = 'carga.session';
const BACKOFFICE_URL = import.meta.env.PROD ? '/backoffice/' : 'http://localhost:5174/';

// Autoridades y administradores entran por el otro proyecto, en el puerto 5174.
function isBackofficeRole(rol: Role | null): boolean {
  return rol === 'ADMIN' || rol === 'AUTHORITY';
}

function subtitle(session: Session): string {
  const who = session.usuarioId ? ` — ${session.usuarioId}` : '';
  if (session.rol === 'OFFICIAL') {
    return `Frontoffice de funcionario${who}`;
  }
  if (session.rol === 'DRIVER') {
    return `Componente móvil (poc)${who}`;
  }
  if (isBackofficeRole(session.rol)) {
    return `Sesión de backoffice${who}`;
  }
  if (session.needsCompany) {
    return `Primera autenticación${who}`;
  }
  return `Frontoffice de empresa${who}`;
}

function pageTitle(
  session: Session | null,
  official: OfficialView,
  citizen: CitizenView,
  closed: boolean,
  publicView: PublicView | null,
): string {
  if (publicView?.name === 'estadisticas') {
    return 'carga.uy - Información pública';
  }
  if (publicView?.name === 'validar') {
    return 'carga.uy - Validar permisos';
  }
  if (!session) {
    return closed ? 'carga.uy - Sesión cerrada' : 'carga.uy - Iniciar sesión';
  }
  if (session.rol === 'DRIVER') {
    return 'carga.uy - Chofer';
  }
  if (isBackofficeRole(session.rol)) {
    return 'carga.uy - Backoffice';
  }
  if (session.needsCompany) {
    return 'carga.uy - Sin empresa';
  }
  if (session.rol === 'CITIZEN') {
    if (citizen.name === 'guias') {
      return 'carga.uy - Gestión de viajes';
    }
    if (citizen.name === 'nueva') {
      return 'carga.uy - Nueva guía';
    }
    if (citizen.name === 'asignar') {
      return 'carga.uy - Asignar guía';
    }
    if (citizen.name === 'casos') {
      return 'carga.uy - Casos';
    }
    if (citizen.name === 'caso') {
      return 'carga.uy - Caso';
    }
    if (citizen.name === 'avisos') {
      return 'carga.uy - Avisos';
    }
    if (citizen.name === 'empresa') {
      return 'carga.uy - Perfil de la empresa';
    }
    return 'carga.uy — Vehículos';
  }
  if (official.name === 'bandeja') {
    return 'carga.uy - Bandeja';
  }
  if (official.name === 'caso') {
    return 'carga.uy - Resolver caso';
  }
  if (official.name === 'empresas') {
    return 'carga.uy - Empresas';
  }
  if (official.name === 'empresa') {
    return 'carga.uy - Empresa';
  }
  if (official.name === 'permisos') {
    return 'carga.uy - Permisos';
  }
  return 'carga.uy - Funcionario';
}

export function App() {
  const sessionRef = useRef<Session | null>(null);
  const [session, setSession] = useState<Session | null>(null);
  const [ready, setReady] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [closed, setClosed] = useState(false);
  const [official, setOfficial] = useState<OfficialView>(readOfficialView);
  const [citizen, setCitizen] = useState<CitizenView>(readCitizenView);
  const [publicView, setPublicView] = useState<PublicView | null>(readPublicView);

  function syncHash() {
    setOfficial(readOfficialView());
    setCitizen(readCitizenView());
    setPublicView(readPublicView());
  }

  useEffect(() => {
    const onHash = () => syncHash();
    window.addEventListener('hashchange', onHash);
    return () => window.removeEventListener('hashchange', onHash);
  }, []);

  useEffect(() => {
    const params = new URLSearchParams(window.location.search);
    const loginProblem = params.get('error');
    if (!loginProblem) {
      return;
    }
    setError(loginProblem);
    params.delete('error');
    const next = params.toString();
    window.history.replaceState(null, '', window.location.pathname + (next ? `?${next}` : '') + window.location.hash);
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
    document.title = pageTitle(session, official, citizen, closed, publicView);
  }, [session, official, citizen, closed, publicView]);

  function applySession(next: Session | null) {
    sessionRef.current = next;
    setSession(next);
    if (next?.usuarioId) {
      sessionStorage.setItem(SESSION_KEY, JSON.stringify(next));
    } else if (!next) {
      sessionStorage.removeItem(SESSION_KEY);
    }
  }

  function goHome(rol: Role) {
    if (rol === 'OFFICIAL') {
      window.location.hash = '#/ruta';
      return;
    }
    if (rol === 'CITIZEN') {
      if (!isCitizenHash(window.location.hash)) {
        window.location.hash = '#/vehiculos';
      }
      return;
    }
    window.history.replaceState(null, '', window.location.pathname + window.location.search);
    syncHash();
  }

  async function signIn(perfil: DevProfile) {
    setError(null);
    setClosed(false);
    try {
      const next = await devLogin(perfil);
      applySession(next);
      if (next.rol && !next.needsCompany) {
        goHome(next.rol);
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
    setClosed(true);
    window.history.replaceState(null, '', window.location.pathname + window.location.search);
    syncHash();
  }


  const citizenSection =
    citizen.name === 'guias' || citizen.name === 'nueva' || citizen.name === 'asignar'
      ? 'guias'
      : citizen.name === 'casos' || citizen.name === 'caso'
        ? 'casos'
        : citizen.name === 'avisos'
          ? 'avisos'
          : citizen.name === 'empresa'
            ? 'empresa'
            : 'vehiculos';

  return (
    <>
      <header>
        <h1>carga.uy</h1>
        <p className="muted">{session ? subtitle(session) : publicView ? 'Consulta pública' : 'Frontoffice'}</p>
        {session?.aviso && <p className="error">{session.aviso}</p>}
      </header>
      {!session && (
        <nav>
          <a href="#/" aria-current={publicView ? undefined : 'page'}>
            Ingresar
          </a>
          <a href="#/validar" aria-current={publicView?.name === 'validar' ? 'page' : undefined}>
            Validar permisos
          </a>
          <a href="#/estadisticas" aria-current={publicView?.name === 'estadisticas' ? 'page' : undefined}>
            Información pública
          </a>
        </nav>
      )}
      {session && (
        <nav>
          {session.rol === 'OFFICIAL' && !session.needsCompany && (
            <>
              <a href="#/ruta" aria-current={official.name === 'ruta' ? 'page' : undefined}>
                Ruta del viaje
              </a>
              <a href="#/bandeja" aria-current={official.name === 'bandeja' ? 'page' : undefined}>
                Bandeja
              </a>
              <a
                href="#/empresas"
                aria-current={official.name === 'empresas' || official.name === 'empresa' ? 'page' : undefined}
              >
                Empresas
              </a>
              <a href="#/permisos" aria-current={official.name === 'permisos' ? 'page' : undefined}>
                Permisos
              </a>
            </>
          )}
          {session.rol === 'CITIZEN' && !session.needsCompany && (
            <>
              <a href="#/vehiculos" aria-current={citizenSection === 'vehiculos' ? 'page' : undefined}>
                Vehículos
              </a>
              <a href="#/empresa" aria-current={citizenSection === 'empresa' ? 'page' : undefined}>
                Empresa
              </a>
              <a href="#/guias" aria-current={citizen.name === 'guias' ? 'page' : undefined}>
                Listado de guías
              </a>
              <a href="#/guias/nueva" aria-current={citizen.name === 'nueva' ? 'page' : undefined}>
                Nueva guía
              </a>
              <a href="#/casos" aria-current={citizenSection === 'casos' ? 'page' : undefined}>
                Casos
              </a>
              <a href="#/avisos" aria-current={citizenSection === 'avisos' ? 'page' : undefined}>
                Avisos
              </a>
            </>
          )}
          <button type="button" onClick={() => void signOut()}>
            Cerrar sesión
          </button>
        </nav>
      )}
      <main>
        {publicView?.name === 'validar' && <PublicPermitScreen />}
        {publicView?.name === 'estadisticas' && <PublicStatisticsScreen />}
        {!publicView && !ready && !session && <p>Cargando…</p>}
        {!publicView && ready && !session && (
          <section>
            {closed && (
              <>
                <h2>Sesión cerrada</h2>
                <p>Volvé a ingresar.</p>
              </>
            )}
            <h2>Ingresar</h2>
            <form action="/login/gubuy" method="get">
              <button type="submit">Iniciar sesión con gub.uy</button>
            </form>
            <p>En desarrollo se puede entrar con un perfil de prueba.</p>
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
        {!publicView && session && isBackofficeRole(session.rol) && (
          <section>
            <h2>Esta sesión es del backoffice</h2>
            <p>Autoridades y administradores trabajan en el backoffice.</p>
            <p>
              <a href={BACKOFFICE_URL}>Ir al backoffice</a>
            </p>
          </section>
        )}
        {!publicView && session?.needsCompany && (
          <NoCompanyScreen cedula={session.cedula ?? null} />
        )}
        {!publicView && session?.rol === 'CITIZEN' && !session.needsCompany && citizen.name === 'vehiculos' && (
          <VehiclesScreen onSignedOut={signedOut} />
        )}
        {!publicView && session?.rol === 'CITIZEN' && !session.needsCompany && citizen.name === 'empresa' && (
          <CompanyProfileScreen onSignedOut={signedOut} />
        )}
        {!publicView && session?.rol === 'CITIZEN' && !session.needsCompany && citizen.name === 'guias' && (
          <WaybillListScreen
            created={citizen.created}
            assigned={citizen.assigned}
            queryError={citizen.error}
            onSignedOut={signedOut}
          />
        )}
        {!publicView && session?.rol === 'CITIZEN' && !session.needsCompany && citizen.name === 'nueva' && (
          <NewWaybillScreen onSignedOut={signedOut} />
        )}
        {!publicView && session?.rol === 'CITIZEN' && !session.needsCompany && citizen.name === 'asignar' && (
          <AssignWaybillScreen waybillId={citizen.id} onSignedOut={signedOut} />
        )}
        {!publicView && session?.rol === 'CITIZEN' && !session.needsCompany && citizen.name === 'casos' && (
          <CitizenCasesScreen onSignedOut={signedOut} />
        )}
        {!publicView && session?.rol === 'CITIZEN' && !session.needsCompany && citizen.name === 'caso' && (
          <CitizenCaseScreen caseId={citizen.id} onSignedOut={signedOut} />
        )}
        {!publicView && session?.rol === 'CITIZEN' && !session.needsCompany && citizen.name === 'avisos' && (
          <CompanyNoticesScreen onSignedOut={signedOut} />
        )}
        {!publicView && session?.rol === 'DRIVER' && <DriverScreen />}
        {!publicView && session?.rol === 'OFFICIAL' && official.name === 'ruta' && (
          <OfficialRouteScreen waybillId={official.waybillId} onSignedOut={signedOut} />
        )}
        {!publicView && session?.rol === 'OFFICIAL' && official.name === 'bandeja' && (
          <OfficialInboxScreen onSignedOut={signedOut} />
        )}
        {!publicView && session?.rol === 'OFFICIAL' && official.name === 'empresas' && (
          <OfficialCompaniesScreen onSignedOut={signedOut} />
        )}
        {!publicView && session?.rol === 'OFFICIAL' && official.name === 'permisos' && (
          <OfficialPermitsScreen onSignedOut={signedOut} />
        )}
        {!publicView && session?.rol === 'OFFICIAL' && official.name === 'empresa' && (
          <OfficialCompanyScreen companyId={official.id} onSignedOut={signedOut} />
        )}
        {!publicView && session?.rol === 'OFFICIAL' && official.name === 'caso' && (
          <OfficialCaseScreen caseId={official.id} onSignedOut={signedOut} />
        )}
      </main>
    </>
  );
}
