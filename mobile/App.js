import { StatusBar } from 'expo-status-bar';
import * as Location from 'expo-location';
import { addNetworkStateListener, getNetworkStateAsync } from 'expo-network';
import { useCallback, useEffect, useState } from 'react';
import { ActivityIndicator, View } from 'react-native';
import { loginWithKeycloak, listAssignedTrips } from './src/api';
import { flushPositions, REPORT_INTERVAL_MS, reportCurrentPosition } from './src/positions';
import { applyLocalTrip, createEvent } from './src/queue';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import { clearDriverName, loadDriverName, loadLog, loadQueue, loadToken, loadTrips, remember, saveDriverName, saveQueue, saveToken, saveTrips, syncLog } from './src/store';
import { synchronize } from './src/sync';
import { IncidentScreen, LoginScreen, TripCourseScreen, TripDetailScreen, TripListScreen } from './src/ui';

const RESULT = {
  APPLIED: 'Aplicado',
  DUPLICATE: 'Ya estaba registrado',
  CONFLICT: 'Aplicado, el viaje cambió mientras no había señal',
  REJECTED: 'Rechazado',
};

export default function App() {
  const [token, setToken] = useState(null);
  const [ready, setReady] = useState(false);
  const [trips, setTrips] = useState([]);
  const [queueCount, setQueueCount] = useState(0);
  const [loading, setLoading] = useState(false);
  const [refreshing, setRefreshing] = useState(false);
  const [sending, setSending] = useState(false);
  const [loggingIn, setLoggingIn] = useState(false);
  const [error, setError] = useState(null);
  const [notice, setNotice] = useState(null);
  const [positionNotice, setPositionNotice] = useState(null);
  const [log, setLog] = useState([]);
  const [online, setOnline] = useState(true);
  const [syncedAt, setSyncedAt] = useState(null);
  const [screen, setScreen] = useState('list');
  const [tripId, setTripId] = useState(null);
  const [driverName, setDriverName] = useState('');
  const reportingPlate = trips.find((trip) => trip.status === 'IN_PROGRESS' && trip.vehicle?.licensePlate)
    ?.vehicle.licensePlate ?? null;

  const runSync = useCallback(async (currentToken) => {
    const queue = await loadQueue();
    setQueueCount(queue.length);
    if (!currentToken || queue.length === 0) {
      return { notices: [] };
    }
    const outcome = await synchronize(currentToken, queue);
    await saveQueue(outcome.queue);
    setQueueCount(outcome.queue.length);
    setLog(await syncLog(outcome.notices, outcome.queue));
    if (!outcome.error && !outcome.unauthorized) {
      setSyncedAt(new Date());
    }
    if (outcome.unauthorized) {
      await saveToken(null);
      setToken(null);
      setNotice('La sesión venció. Volvé a ingresar para enviar lo que quedó pendiente.');
      return outcome;
    }
    if (outcome.error) {
      setNotice('Sin señal. Los eventos quedaron guardados en el teléfono.');
      return outcome;
    }
    const last = outcome.notices.at(-1);
    if (last && (last.result === 'CONFLICT' || last.result === 'REJECTED')) {
      const label = RESULT[last.result] || last.result;
      setNotice(last.reason ? `${label}. ${last.reason}` : label);
    }
    return outcome;
  }, []);

  const refresh = useCallback(async (currentToken, { quiet } = {}) => {
    if (!currentToken) {
      return;
    }
    if (!quiet) {
      setRefreshing(true);
    }
    const local = await loadTrips();
    setTrips(local);
    setLog(await loadLog());
    setQueueCount((await loadQueue()).length);
    try {
      const remote = await listAssignedTrips(currentToken);
      const finished = local.filter((trip) => trip.status === 'FINISHED'
        && !remote.some((item) => String(item.tripId) === String(trip.tripId)));
      const merged = [...remote, ...finished];
      await saveTrips(merged);
      setTrips(merged);
      const name = merged.find((trip) => trip.driverName)?.driverName;
      if (name) {
        await saveDriverName(name);
        setDriverName(name);
      }
      setError(null);
      await runSync(currentToken);
    } catch (err) {
      if (err.status === 401) {
        await saveToken(null);
        setToken(null);
        setNotice('La sesión venció. Volvé a ingresar para enviar lo que quedó pendiente.');
        return;
      }
      if (local.length === 0) {
        setError(err.message || 'No se pudieron cargar los viajes.');
      }
      await runSync(currentToken);
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, [runSync]);

  useEffect(() => {
    Promise.all([loadToken(), loadDriverName()])
      .then(([saved, name]) => {
        setToken(saved);
        setDriverName(name || '');
      })
      .finally(() => setReady(true));
  }, []);

  useEffect(() => {
    if (!token) {
      return undefined;
    }
    setLoading(true);
    refresh(token);
    getNetworkStateAsync().then((state) => setOnline(Boolean(state.isConnected))).catch(() => {});
    const subscription = addNetworkStateListener((state) => {
      setOnline(Boolean(state.isConnected));
      if (state.isConnected) {
        refresh(token, { quiet: true });
        flushPositions().then((result) => {
          if (result.message !== 'Sin posiciones pendientes.') {
            setPositionNotice(result.message);
          }
        });
      }
    });
    return () => subscription.remove();
  }, [token, refresh]);

  useEffect(() => {
    if (!reportingPlate) {
      return undefined;
    }
    let stopped = false;
    const tick = async () => {
      const result = await reportCurrentPosition(reportingPlate);
      if (!stopped) {
        setPositionNotice(result.message);
      }
    };
    tick();
    const timer = setInterval(tick, REPORT_INTERVAL_MS);
    return () => {
      stopped = true;
      clearInterval(timer);
    };
  }, [reportingPlate]);

  async function enter() {
    setLoggingIn(true);
    setError(null);
    try {
      const next = await loginWithKeycloak();
      // Login de prueba, sin OAuth: const next = await loginWithMock();
      await saveToken(next.token);
      if (next.name) {
        await saveDriverName(next.name);
        setDriverName(next.name);
      }
      setToken(next.token);
    } catch (err) {
      setError(err.message || 'No se pudo ingresar.');
    } finally {
      setLoggingIn(false);
    }
  }

  async function register(trip, type, description, photoUri) {
    setSending(true);
    setError(null);
    setNotice(null);
    try {
      const event = createEvent({
        trip,
        type,
        description,
        photoUri,
        coords: await currentPosition(),
      });
      await remember(event);
      const nextTrips = applyLocalTrip(trips, event);
      await saveTrips(nextTrips);
      setTrips(nextTrips);
      setQueueCount((await loadQueue()).length);
      setLog(await loadLog());
      const outcome = await runSync(token);
      return outcome.notices?.find((item) => item.eventId === event.id) || { result: 'QUEUED' };
    } catch (err) {
      setError(err.message || 'No se pudo guardar el evento.');
      return null;
    } finally {
      setSending(false);
    }
  }

  const trip = trips.find((item) => String(item.tripId) === String(tripId)) ?? null;
  const tripEvents = log
    .filter((event) => String(event.tripId) === String(tripId))
    .sort((a, b) => String(a.occurredAt).localeCompare(String(b.occurredAt)));

  function openTrip(item) {
    setError(null);
    setNotice(null);
    setTripId(item.tripId);
    setScreen(item.status === 'IN_PROGRESS' ? 'course' : 'detail');
  }

  function backToList() {
    setError(null);
    setNotice(null);
    setScreen('list');
  }

  async function startTrip() {
    const result = await register(trip, 'TRIP_STARTED');
    if (result?.result && result.result !== 'REJECTED') {
      setScreen('course');
    }
  }

  async function registerPartial(type) {
    await register(trip, type);
  }

  async function saveIncident(type, detail, photoUri) {
    const text = [type, detail.trim()].filter(Boolean).join('. ');
    const result = await register(trip, 'INCIDENT', text, photoUri);
    if (result?.result && result.result !== 'REJECTED') {
      setScreen('course');
    }
  }

  async function finishTrip() {
    const result = await register(trip, 'TRIP_FINISHED');
    if (result?.result && result.result !== 'REJECTED') {
      setScreen('list');
    }
  }

  if (!ready) {
    return (
      <View style={boot.screen}>
        <ActivityIndicator color="#163E63" />
      </View>
    );
  }

  const pendingCount = log.filter((event) => !event.synced).length;
  const listNotice = [notice, positionProblem(positionNotice)].filter(Boolean).join(' ');
  let content = <LoginScreen busy={loggingIn} error={error} notice={notice} onLogin={enter} />;
  if (token && trip && screen === 'incident') {
    content = (
      <IncidentScreen
        sending={sending}
        error={error}
        onBack={() => setScreen('course')}
        onSave={saveIncident}
      />
    );
  } else if (token && trip && screen === 'course') {
    content = (
      <TripCourseScreen
        trip={trip}
        events={tripEvents}
        online={online}
        sending={sending}
        error={error}
        notice={notice}
        onBack={backToList}
        onPartial={registerPartial}
        onIncident={() => { setError(null); setNotice(null); setScreen('incident'); }}
        onFinish={finishTrip}
      />
    );
  } else if (token && trip && screen === 'detail') {
    content = (
      <TripDetailScreen
        trip={trip}
        sending={sending}
        error={error}
        notice={notice}
        onBack={backToList}
        onStart={startTrip}
      />
    );
  } else if (token) {
    content = (
      <TripListScreen
        trips={trips}
        driverName={driverName}
        pendingCount={pendingCount}
        syncedAt={syncedAt}
        online={online}
        loading={loading}
        refreshing={refreshing}
        error={error}
        notice={listNotice}
        onRefresh={() => refresh(token)}
        onOpen={openTrip}
        onLogout={logout}
      />
    );
  }

  async function logout() {
    await saveToken(null);
    await clearDriverName();
    setToken(null);
    setDriverName('');
    setScreen('list');
    setTripId(null);
  }

  return (
    <SafeAreaProvider>
      <View style={boot.screen}>
        <StatusBar style="light" />
        {content}
      </View>
    </SafeAreaProvider>
  );
}

async function currentPosition() {
  try {
    const permission = await Location.requestForegroundPermissionsAsync();
    if (!permission.granted) {
      return null;
    }
    const position = await Promise.race([
      Location.getCurrentPositionAsync({ accuracy: Location.Accuracy.Balanced }),
      new Promise((resolve) => setTimeout(() => resolve(null), 8000)),
    ]);
    if (!position?.coords) {
      return null;
    }
    return { latitude: position.coords.latitude, longitude: position.coords.longitude };
  } catch {
    return null;
  }
}


function positionProblem(message) {
  if (!message || message === 'Ubicación publicada.' || message === 'Sin posiciones pendientes.') {
    return null;
  }
  if (message.endsWith('ubicaciones publicadas.')) {
    return null;
  }
  return message;
}

const boot = {
  screen: { flex: 1, backgroundColor: '#10263B' },
};
