import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react';
import { backofficeLogin, devLogin, getSession, logout, messageOf } from './api';
import {
  isCitizenHash,
  readAdminView,
  readAuthorityView,
  readCitizenView,
  readOfficialView,
  type AdminView,
  type AuthorityView,
  type CitizenView,
  type OfficialView,
} from './navigation';
import { AssignWaybillScreen } from './screens/AssignWaybillScreen';
import { AuthorityHomeScreen } from './screens/AuthorityHomeScreen';
import { BackofficeUsersScreen } from './screens/BackofficeUsersScreen';
import { InspectionParametersScreen } from './screens/InspectionParametersScreen';
import { CitizenCaseScreen } from './screens/CitizenCaseScreen';
import { CitizenCasesScreen } from './screens/CitizenCasesScreen';
import { DriverScreen } from './screens/DriverScreen';
import { NoCompanyScreen } from './screens/NoCompanyScreen';
import { NewWaybillScreen } from './screens/NewWaybillScreen';
import { OfficialCaseScreen } from './screens/OfficialCaseScreen';
import { OfficialCompaniesScreen } from './screens/OfficialCompaniesScreen';
import { OfficialCompanyScreen } from './screens/OfficialCompanyScreen';
import { OfficialsScreen } from './screens/OfficialsScreen';
import { OfficialInboxScreen } from './screens/OfficialInboxScreen';
import { OfficialRouteScreen } from './screens/OfficialRouteScreen';
import { VehiclesScreen } from './screens/VehiclesScreen';
import { WaybillListScreen } from './screens/WaybillListScreen';
import type { DevProfile, Role, Session } from './types';

const SESSION_KEY = 'carga.session';

function subtitle(session: Session): string {
  const who = session.usuarioId ? ` — ${session.usuarioId}` : '';
  if (session.rol === 'OFFICIAL') {
    return `Frontoffice de funcionario${who}`;
  }
  if (session.rol === 'DRIVER') {
    return `Componente móvil (poc)${who}`;
  }
  if (session.rol === 'ADMIN') {
    return `Backoffice de administración${who}`;
  }
  if (session.rol === 'AUTHORITY') {
    return `Backoffice de autoridad${who}`;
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
  admin: AdminView,
  closed: boolean,
): string {
  if (!session) {
    return closed ? 'carga.uy - Sesión cerrada' : 'carga.uy - Iniciar sesión';
  }
  if (session.rol === 'DRIVER') {
    return 'carga.uy - Chofer';
  }
  if (session.rol === 'ADMIN') {
    if (admin.name === 'parametros') {
      return 'carga.uy - Parámetros';
    }
    return admin.name === 'funcionarios' ? 'carga.uy - Funcionarios' : 'carga.uy - Usuarios';
  }
  if (session.rol === 'AUTHORITY') {
    return 'carga.uy - Reportes';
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
  const [admin, setAdmin] = useState<AdminView>(readAdminView);
  const [authority, setAuthority] = useState<AuthorityView>(readAuthorityView);

  function syncHash() {
    setOfficial(readOfficialView());
    setCitizen(readCitizenView());
    setAdmin(readAdminView());
    setAuthority(readAuthorityView());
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
    document.title = pageTitle(session, official, citizen, admin, closed);
  }, [session, official, citizen, admin, closed]);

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
    if (rol === 'ADMIN') {
      window.location.hash = '#/usuarios';
      return;
    }
    if (rol === 'AUTHORITY') {
      window.location.hash = '#/reportes';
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

  async function signInBackoffice(event: FormEvent<HTMLFormElement>) {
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
      if (next.rol && !next.needsCompany) {
        goHome(next.rol);
      }
    } catch (err) {
      applySession(null);
      setError(messageOf(err, 'No se pudo iniciar sesión.'));
    }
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
        : 'vehiculos';

  return (
    <>
      <header>
        <h1>carga.uy</h1>
        <p className="muted">{session ? subtitle(session) : 'Frontoffice'}</p>
        {session?.aviso && <p className="error">{session.aviso}</p>}
      </header>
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
            </>
          )}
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
            </>
          )}
          {session.rol === 'AUTHORITY' && (
            <a href="#/reportes" aria-current={authority.name === 'reportes' ? 'page' : undefined}>
              Reportes
            </a>
          )}
          {session.rol === 'CITIZEN' && !session.needsCompany && (
            <>
              <a href="#/vehiculos" aria-current={citizenSection === 'vehiculos' ? 'page' : undefined}>
                Vehículos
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
            <h3>Acceso interno (autoridades y administradores)</h3>
            <form onSubmit={(event) => void signInBackoffice(event)}>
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
        {session?.needsCompany && (
          <NoCompanyScreen cedula={session.cedula ?? null} />
        )}
        {session?.rol === 'CITIZEN' && !session.needsCompany && citizen.name === 'vehiculos' && (
          <VehiclesScreen onSignedOut={signedOut} />
        )}
        {session?.rol === 'CITIZEN' && !session.needsCompany && citizen.name === 'guias' && (
          <WaybillListScreen
            created={citizen.created}
            assigned={citizen.assigned}
            queryError={citizen.error}
            onSignedOut={signedOut}
          />
        )}
        {session?.rol === 'CITIZEN' && !session.needsCompany && citizen.name === 'nueva' && (
          <NewWaybillScreen onSignedOut={signedOut} />
        )}
        {session?.rol === 'CITIZEN' && !session.needsCompany && citizen.name === 'asignar' && (
          <AssignWaybillScreen waybillId={citizen.id} onSignedOut={signedOut} />
        )}
        {session?.rol === 'CITIZEN' && !session.needsCompany && citizen.name === 'casos' && (
          <CitizenCasesScreen onSignedOut={signedOut} />
        )}
        {session?.rol === 'CITIZEN' && !session.needsCompany && citizen.name === 'caso' && (
          <CitizenCaseScreen caseId={citizen.id} onSignedOut={signedOut} />
        )}
        {session?.rol === 'DRIVER' && <DriverScreen />}
        {session?.rol === 'OFFICIAL' && official.name === 'ruta' && (
          <OfficialRouteScreen waybillId={official.waybillId} onSignedOut={signedOut} />
        )}
        {session?.rol === 'OFFICIAL' && official.name === 'bandeja' && <OfficialInboxScreen onSignedOut={signedOut} />}
        {session?.rol === 'OFFICIAL' && official.name === 'empresas' && (
          <OfficialCompaniesScreen onSignedOut={signedOut} />
        )}
        {session?.rol === 'OFFICIAL' && official.name === 'empresa' && (
          <OfficialCompanyScreen companyId={official.id} onSignedOut={signedOut} />
        )}
        {session?.rol === 'OFFICIAL' && official.name === 'caso' && (
          <OfficialCaseScreen caseId={official.id} onSignedOut={signedOut} />
        )}
        {session?.rol === 'ADMIN' && admin.name === 'usuarios' && <BackofficeUsersScreen onSignedOut={signedOut} />}
        {session?.rol === 'ADMIN' && admin.name === 'funcionarios' && <OfficialsScreen onSignedOut={signedOut} />}
        {session?.rol === 'ADMIN' && admin.name === 'parametros' && (
          <InspectionParametersScreen onSignedOut={signedOut} />
        )}
        {session?.rol === 'AUTHORITY' && authority.name === 'reportes' && (
          <AuthorityHomeScreen onSignedOut={signedOut} />
        )}
      </main>
    </>
  );
}
