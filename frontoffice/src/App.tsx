import { useCallback, useEffect, useRef, useState } from 'react';
import { getSession, messageOf, unreadCompanyNotifications } from './api';
import {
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
import { NewWaybillScreen } from './screens/NewWaybillScreen';
import { OfficialCaseScreen } from './screens/OfficialCaseScreen';
import { OfficialCompaniesScreen } from './screens/OfficialCompaniesScreen';
import { OfficialCompanyScreen } from './screens/OfficialCompanyScreen';
import { OfficialInboxScreen } from './screens/OfficialInboxScreen';
import { OfficialPermitsScreen } from './screens/OfficialPermitsScreen';
import { PublicPermitScreen } from './screens/PublicPermitScreen';
import { PublicStatisticsScreen } from './screens/PublicStatisticsScreen';
import { OfficialRouteScreen } from './screens/OfficialRouteScreen';
import { OfficialTripScreen } from './screens/OfficialTripScreen';
import { OfficialTripsScreen } from './screens/OfficialTripsScreen';
import { OfficialWeighingsScreen } from './screens/OfficialWeighingsScreen';
import { VehiclesScreen } from './screens/VehiclesScreen';
import { WaybillListScreen } from './screens/WaybillListScreen';
import { BellIcon, LoginIcon, ProfileIcon, TruckMark } from './icons';
import type { Role, Session } from './types';

const SESSION_KEY = 'carga.session';
const LOGGED_OUT_KEY = 'carga.loggedOut';
const BACKOFFICE_URL = import.meta.env.PROD ? '/backoffice/' : 'http://localhost:5174/';

// Autoridades y administradores entran por el otro proyecto, en el puerto 5174.
function isBackofficeRole(rol: Role | null): boolean {
  return rol === 'ADMIN' || rol === 'AUTHORITY';
}

function pageTitle(
  session: Session | null,
  official: OfficialView,
  citizen: CitizenView,
  publicView: PublicView | null,
): string {
  if (
    publicView?.name === 'estadisticas' ||
    ((!session || session.needsCompany) && publicView == null)
  ) {
    return 'carga.uy - Inicio';
  }
  if (publicView?.name === 'validar') {
    return 'carga.uy - Validar permisos';
  }
  if (!session) {
    return 'carga.uy - Inicio';
  }
  if (session.rol === 'DRIVER') {
    return 'carga.uy - Chofer';
  }
  if (isBackofficeRole(session.rol)) {
    return 'carga.uy - Backoffice';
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
  if (official.name === 'viajes') {
    return 'carga.uy - Viajes';
  }
  if (official.name === 'viaje') {
    return 'carga.uy - Viaje';
  }
  if (official.name === 'pesajes') {
    return 'carga.uy - Pesajes';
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
  const [unread, setUnread] = useState<number | null>(null);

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
    document.title = pageTitle(session, official, citizen, publicView);
  }, [session, official, citizen, publicView]);

  const unreadSeq = useRef(0);
  const refreshUnread = useCallback(() => {
    if (!session || session.rol !== 'CITIZEN' || session.needsCompany) {
      setUnread(null);
      return;
    }
    const seq = unreadSeq.current + 1;
    unreadSeq.current = seq;
    unreadCompanyNotifications()
      .then((result) => {
        if (unreadSeq.current === seq) {
          setUnread(result.noLeidas);
        }
      })
      .catch(() => {
        if (unreadSeq.current === seq) {
          setUnread(null);
        }
      });
  }, [session]);

  useEffect(() => {
    refreshUnread();
  }, [refreshUnread, citizen.name]);

  useEffect(() => {
    const onChange = () => {
      refreshUnread();
    };
    window.addEventListener('carga:notices-changed', onChange);
    return () => window.removeEventListener('carga:notices-changed', onChange);
  }, [refreshUnread]);

  useEffect(() => {
    if (!ready || sessionStorage.getItem(LOGGED_OUT_KEY) !== '1') {
      return;
    }
    sessionStorage.removeItem(LOGGED_OUT_KEY);
    if (session) {
      return;
    }
    setClosed(true);
    const timer = window.setTimeout(() => setClosed(false), 4000);
    return () => window.clearTimeout(timer);
  }, [ready, session]);

  function applySession(next: Session | null) {
    sessionRef.current = next;
    setSession(next);
    if (next?.usuarioId) {
      sessionStorage.setItem(SESSION_KEY, JSON.stringify(next));
    } else if (!next) {
      sessionStorage.removeItem(SESSION_KEY);
    }
  }

  const signedOut = useCallback((message?: string) => {
    sessionRef.current = null;
    setSession(null);
    sessionStorage.removeItem(SESSION_KEY);
    setError(message ?? null);
  }, []);

  function signOut() {
    sessionStorage.setItem(LOGGED_OUT_KEY, '1');
    sessionStorage.removeItem(SESSION_KEY);
    window.location.assign('/logout');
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

  const showPublicStats =
    publicView?.name === 'estadisticas' ||
    (ready && !session && publicView == null) ||
    (!!session?.needsCompany && publicView == null);

  return (
    <>
      <header className="topbar">
        <div className="topbar-inner">
        <a className="brand" href="#/">
          <TruckMark />
          carga.uy
        </a>
        {(!session || session.needsCompany) && (
          <nav>
            <a href="#/" aria-current={showPublicStats ? 'page' : undefined}>
              Inicio
            </a>
            <a href="#/validar" aria-current={publicView?.name === 'validar' ? 'page' : undefined}>
              Validar permisos
            </a>
          </nav>
        )}
        {session && !session.needsCompany && (
        <nav>
          {session.rol === 'OFFICIAL' && !session.needsCompany && (
            <>
              <a href="#/inicio" aria-current={publicView?.name === 'estadisticas' ? 'page' : undefined}>
                Inicio
              </a>
              <a href="#/validar" aria-current={publicView?.name === 'validar' ? 'page' : undefined}>
                Validar permisos
              </a>
              <a href="#/viajes" aria-current={!publicView && (official.name === 'viajes' || official.name === 'viaje') ? 'page' : undefined}>
                Viajes
              </a>
              <a href="#/pesajes" aria-current={!publicView && official.name === 'pesajes' ? 'page' : undefined}>
                Pesajes
              </a>
              <a href="#/ruta" aria-current={!publicView && official.name === 'ruta' ? 'page' : undefined}>
                Ruta del viaje
              </a>
              <a href="#/bandeja" aria-current={!publicView && official.name === 'bandeja' ? 'page' : undefined}>
                Bandeja
              </a>
              <a
                href="#/empresas"
                aria-current={!publicView && (official.name === 'empresas' || official.name === 'empresa') ? 'page' : undefined}
              >
                Empresas
              </a>
              <a href="#/permisos" aria-current={!publicView && official.name === 'permisos' ? 'page' : undefined}>
                Permisos
              </a>
            </>
          )}
          {session.rol === 'DRIVER' && (
            <>
              <a href="#/inicio" aria-current={publicView?.name === 'estadisticas' ? 'page' : undefined}>
                Inicio
              </a>
              <a href="#/validar" aria-current={publicView?.name === 'validar' ? 'page' : undefined}>
                Validar permisos
              </a>
              <a href="#/" aria-current={!publicView ? 'page' : undefined}>
                Viajes
              </a>
            </>
          )}
          {session.rol === 'CITIZEN' && !session.needsCompany && (
            <>
              <a href="#/inicio" aria-current={publicView?.name === 'estadisticas' ? 'page' : undefined}>
                Inicio
              </a>
              <a href="#/vehiculos" aria-current={!publicView && citizenSection === 'vehiculos' ? 'page' : undefined}>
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
        </nav>
        )}
        <div className="session-slot">
          {session?.needsCompany && (
            <p className="header-warning" role="status">
              Todavía no estás asociado a una empresa.
            </p>
          )}
          {session?.rol === 'CITIZEN' && !session.needsCompany && (
            <>
              <a
                className="bell"
                href="#/avisos"
                aria-label={unread == null ? 'Avisos' : unread === 1 ? 'Avisos, 1 sin leer' : `Avisos, ${unread} sin leer`}
                aria-current={!publicView && citizenSection === 'avisos' ? 'page' : undefined}
              >
                <BellIcon />
                {unread != null && <span className={unread > 0 ? 'bell-count has-unread' : 'bell-count'}>{unread}</span>}
              </a>
              <a
                className="corner-link"
                href="#/empresa"
                aria-current={!publicView && citizenSection === 'empresa' ? 'page' : undefined}
              >
                <ProfileIcon />
                Perfil
              </a>
            </>
          )}
          {session?.rol === 'OFFICIAL' && session.nombre && (
            <span className="session-name">{session.nombre}</span>
          )}
          {session ? (
            <button type="button" className="pill" onClick={() => void signOut()}>
              Cerrar sesión
            </button>
          ) : (
            <>
              {/* gub.uy: el ambiente de prueba responde invalid_client.
              <a className="pill" href="/login/gubuy">
                <LoginIcon />
                <span>Ingresar</span>
              </a>
              */}
              <a className="pill" href="/login/keycloak">
                <LoginIcon />
                <span>Ingresar</span>
              </a>
            </>
          )}
        </div>
        </div>
      </header>
      {session?.aviso && <p className="banner error">{session.aviso}</p>}
      {error && <p className="banner error">{error}</p>}
      {closed && !error && (
        <p className="banner ok" role="status">
          Sesión cerrada correctamente.
        </p>
      )}
      <main>
        {publicView?.name === 'validar' && <PublicPermitScreen />}
        {showPublicStats && <PublicStatisticsScreen />}
        {!publicView && !ready && !session && <p>Cargando…</p>}
        {!publicView && session && isBackofficeRole(session.rol) && (
          <section>
            <h2>Esta sesión es del backoffice</h2>
            <p>Autoridades y administradores trabajan en el backoffice.</p>
            <p>
              <a href={BACKOFFICE_URL}>Ir al backoffice</a>
            </p>
          </section>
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
        {!publicView && session?.rol === 'DRIVER' && <DriverScreen onSignedOut={signedOut} />}
        {!publicView && session?.rol === 'OFFICIAL' && official.name === 'viajes' && (
          <OfficialTripsScreen onSignedOut={signedOut} />
        )}
        {!publicView && session?.rol === 'OFFICIAL' && official.name === 'viaje' && (
          <OfficialTripScreen waybillId={official.id} onSignedOut={signedOut} />
        )}
        {!publicView && session?.rol === 'OFFICIAL' && official.name === 'pesajes' && (
          <OfficialWeighingsScreen onSignedOut={signedOut} />
        )}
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
          <OfficialCompanyScreen
            companyId={official.id}
            focusPermits={official.focus === 'permisos'}
            onSignedOut={signedOut}
          />
        )}
        {!publicView && session?.rol === 'OFFICIAL' && official.name === 'caso' && (
          <OfficialCaseScreen caseId={official.id} onSignedOut={signedOut} />
        )}
      </main>
      <footer className="site-footer">
        <div className="site-footer-inner">
          <strong>carga.uy</strong>
          <a href="#/inicio">Inicio</a>
          <a href="#/validar">Validar permisos</a>
          {!session && <a href="/login/keycloak">Ingresar</a>}
        </div>
      </footer>
    </>
  );
}
