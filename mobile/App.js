import { StatusBar } from 'expo-status-bar';
import { manipulateAsync, SaveFormat } from 'expo-image-manipulator';
import * as ImagePicker from 'expo-image-picker';
import * as Location from 'expo-location';
import { addNetworkStateListener } from 'expo-network';
import { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  FlatList,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { loginWithKeycloak, listAssignedTrips } from './src/api';
import { applyLocalTrip, createEvent } from './src/queue';
import { loadQueue, loadToken, loadTrips, remember, saveQueue, saveToken, saveTrips } from './src/store';
import { synchronize } from './src/sync';

const STATUS = {
  ASSIGNED: 'Asignado',
  IN_PROGRESS: 'En curso',
};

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
  const [eventTripId, setEventTripId] = useState(null);

  const runSync = useCallback(async (currentToken) => {
    const queue = await loadQueue();
    setQueueCount(queue.length);
    if (!currentToken || queue.length === 0) {
      return { notices: [] };
    }
    const outcome = await synchronize(currentToken, queue);
    await saveQueue(outcome.queue);
    setQueueCount(outcome.queue.length);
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
    if (last) {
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
    setQueueCount((await loadQueue()).length);
    try {
      const remote = await listAssignedTrips(currentToken);
      await saveTrips(remote);
      setTrips(remote);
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
    loadToken()
      .then((saved) => setToken(saved))
      .finally(() => setReady(true));
  }, []);

  useEffect(() => {
    if (!token) {
      return undefined;
    }
    setLoading(true);
    refresh(token);
    const subscription = addNetworkStateListener((state) => {
      if (state.isConnected) {
        refresh(token, { quiet: true });
      }
    });
    return () => subscription.remove();
  }, [token, refresh]);

  async function enter() {
    setLoggingIn(true);
    setError(null);
    try {
      const next = await loginWithKeycloak();
      // Login de prueba, sin OAuth: const next = await loginWithMock();
      await saveToken(next);
      setToken(next);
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
      const outcome = await runSync(token);
      return outcome.notices?.find((item) => item.eventId === event.id) || { result: 'QUEUED' };
    } catch (err) {
      setError(err.message || 'No se pudo guardar el evento.');
      return null;
    } finally {
      setSending(false);
    }
  }

  const eventTrip = trips.find((trip) => String(trip.tripId) === String(eventTripId)) ?? null;

  function openEvent(trip) {
    setError(null);
    setNotice(null);
    setEventTripId(trip.tripId);
  }

  async function registerFromScreen(trip, type, description, photoUri) {
    const result = await register(trip, type, description, photoUri);
    if (result?.result && result.result !== 'REJECTED') {
      setEventTripId(null);
    }
    return result;
  }

  if (!ready) {
    return (
      <View style={styles.screen}>
        <ActivityIndicator color="#0f6e56" style={styles.loader} />
      </View>
    );
  }

  let content = <Login busy={loggingIn} error={error} notice={notice} onLogin={enter} />;
  if (token && eventTrip) {
    content = (
      <AddEventScreen
        trip={eventTrip}
        sending={sending}
        error={error}
        notice={notice}
        onBack={() => setEventTripId(null)}
        onRegister={registerFromScreen}
      />
    );
  } else if (token) {
    content = (
      <TripList
        trips={trips}
        queueCount={queueCount}
        loading={loading}
        refreshing={refreshing}
        sending={sending}
        error={error}
        notice={notice}
        onRefresh={() => refresh(token)}
        onAddEvent={openEvent}
      />
    );
  }

  return (
    <View style={styles.screen}>
      <StatusBar style="dark" />
      {content}
    </View>
  );
}

function Login({ busy, error, notice, onLogin }) {
  return (
    <View style={styles.login}>
      <Text style={styles.brand}>Carga.UY</Text>
      <Text style={styles.title}>Ingreso del chofer</Text>
      <Text style={styles.lead}>
        Ingresá con Keycloak como juan.perez (contraseña juan.perez), chofer del STP 4521. Si se corta la señal, los eventos quedan en el teléfono hasta poder enviarlos.
      </Text>
      {error ? <Text style={styles.error}>{error}</Text> : null}
      {notice ? <Text style={styles.notice}>{notice}</Text> : null}
      {/* gub.uy queda afuera: el ambiente de prueba responde invalid_client.
      <Pressable style={styles.button} disabled={busy} onPress={onLogin}>
        <Text style={styles.buttonText}>{busy ? 'Esperando a gub.uy…' : 'Ingresar con gub.uy'}</Text>
      </Pressable>
      */}
      <Pressable style={styles.button} disabled={busy} onPress={onLogin}>
        <Text style={styles.buttonText}>{busy ? 'Esperando a Keycloak…' : 'Ingresar con Keycloak'}</Text>
      </Pressable>
    </View>
  );
}

function TripList({ trips, queueCount, loading, refreshing, sending, error, notice, onRefresh, onAddEvent }) {
  const pending = queueCount === 1 ? '1 evento pendiente de enviar' : `${queueCount} eventos pendientes de enviar`;
  return (
    <View style={styles.listScreen}>
      <View style={styles.header}>
        <View>
          <Text style={styles.brandSmall}>Carga.UY</Text>
          <Text style={styles.title}>Viajes asignados</Text>
          <Text style={styles.meta}>{queueCount > 0 ? pending : 'Guardados en este teléfono'}</Text>
        </View>
      </View>
      {error ? <Text style={[styles.error, styles.errorInset]}>{error}</Text> : null}
      {notice ? <Text style={[styles.notice, styles.errorInset]}>{notice}</Text> : null}
      {loading ? (
        <ActivityIndicator color="#0f6e56" style={styles.loader} />
      ) : (
        <FlatList
          data={trips}
          keyExtractor={(trip) => String(trip.tripId)}
          refreshControl={<RefreshControl refreshing={refreshing} onRefresh={onRefresh} />}
          contentContainerStyle={trips.length === 0 ? styles.emptyWrap : styles.list}
          ListEmptyComponent={<Text style={styles.empty}>No tenés viajes asignados ni en curso.</Text>}
          renderItem={({ item }) => <TripCard trip={item} sending={sending} onAddEvent={onAddEvent} />}
        />
      )}
    </View>
  );
}

function TripCard({ trip, sending, onAddEvent }) {
  return (
    <View style={styles.card}>
      <Text style={styles.route}>
        {trip.origin} → {trip.destination}
      </Text>
      <Text style={styles.status}>{STATUS[trip.status] || trip.status}</Text>
      <Text style={styles.meta}>Fecha {trip.scheduledDate}</Text>
      <Text style={styles.meta}>
        {trip.cargoType} · {trip.cargoVolume} · {trip.clientIndustry}
      </Text>
      <Text style={styles.meta}>
        Vehículo {trip.vehicle?.licensePlate || 'sin matrícula'} · versión {trip.version}
      </Text>
      <Pressable style={styles.button} disabled={sending} onPress={() => onAddEvent(trip)}>
        <Text style={styles.buttonText}>Agregar evento</Text>
      </Pressable>
    </View>
  );
}

function AddEventScreen({ trip, sending, error, notice, onBack, onRegister }) {
  const [incident, setIncident] = useState('');
  const [photoUri, setPhotoUri] = useState(null);
  const [incidentMessage, setIncidentMessage] = useState(null);
  const assigned = trip.status === 'ASSIGNED';
  const inProgress = trip.status === 'IN_PROGRESS';

  async function choosePhoto() {
    const permission = await ImagePicker.requestMediaLibraryPermissionsAsync();
    if (!permission.granted) {
      setIncidentMessage('Hace falta permiso para elegir una foto.');
      return;
    }
    const picked = await ImagePicker.launchImageLibraryAsync({
      mediaTypes: ['images'],
      quality: 0.7,
    });
    if (picked.canceled || !picked.assets?.[0]) {
      return;
    }
    const jpeg = await manipulateAsync(picked.assets[0].uri, [], {
      compress: 0.7,
      format: SaveFormat.JPEG,
    });
    setPhotoUri(jpeg.uri);
    setIncidentMessage(null);
  }

  async function registerIncident() {
    setIncidentMessage(null);
    const text = incident.trim() || 'Incidente en ruta';
    await onRegister(trip, 'INCIDENT', text, photoUri);
  }

  return (
    <View style={styles.listScreen}>
      <View style={styles.header}>
        <View style={styles.headerText}>
          <Pressable onPress={onBack} disabled={sending} hitSlop={8}>
            <Text style={styles.back}>Volver</Text>
          </Pressable>
          <Text style={styles.title}>Agregar evento</Text>
          <Text style={styles.route}>
            {trip.origin} → {trip.destination}
          </Text>
          <Text style={styles.status}>{STATUS[trip.status] || trip.status}</Text>
        </View>
      </View>
      {error ? <Text style={[styles.error, styles.errorInset]}>{error}</Text> : null}
      {notice ? <Text style={[styles.notice, styles.errorInset]}>{notice}</Text> : null}
      <ScrollView contentContainerStyle={styles.list} keyboardShouldPersistTaps="handled">
        {assigned ? (
          <Pressable style={styles.button} disabled={sending} onPress={() => onRegister(trip, 'TRIP_STARTED')}>
            <Text style={styles.buttonText}>{sending ? 'Guardando…' : 'Iniciar viaje'}</Text>
          </Pressable>
        ) : null}
        {inProgress ? (
          <View>
            <Pressable style={styles.button} disabled={sending} onPress={() => onRegister(trip, 'PARTIAL_LOAD')}>
              <Text style={styles.buttonText}>Carga parcial</Text>
            </Pressable>
            <Pressable style={styles.button} disabled={sending} onPress={() => onRegister(trip, 'PARTIAL_UNLOAD')}>
              <Text style={styles.buttonText}>Descarga parcial</Text>
            </Pressable>
            <Text style={styles.section}>Incidente</Text>
            <TextInput
              style={styles.input}
              value={incident}
              onChangeText={setIncident}
              placeholder="Qué pasó"
              placeholderTextColor="#8a8378"
              editable={!sending}
            />
            <Pressable style={styles.button} disabled={sending} onPress={choosePhoto}>
              <Text style={styles.buttonText}>{photoUri ? 'Cambiar foto' : 'Elegir foto'}</Text>
            </Pressable>
            {photoUri ? <Text style={styles.meta}>Foto lista para enviar</Text> : null}
            <Pressable style={styles.button} disabled={sending} onPress={registerIncident}>
              <Text style={styles.buttonText}>Registrar incidente</Text>
            </Pressable>
            {incidentMessage ? <Text style={styles.incidentMessage}>{incidentMessage}</Text> : null}
            <Pressable style={styles.button} disabled={sending} onPress={() => onRegister(trip, 'TRIP_FINISHED')}>
              <Text style={styles.buttonText}>Finalizar viaje</Text>
            </Pressable>
          </View>
        ) : null}
        {!assigned && !inProgress ? (
          <Text style={styles.empty}>Este viaje no admite eventos.</Text>
        ) : null}
      </ScrollView>
    </View>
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

const styles = StyleSheet.create({
  screen: {
    flex: 1,
    backgroundColor: '#f4f1ea',
  },
  login: {
    flex: 1,
    justifyContent: 'center',
    paddingHorizontal: 28,
    paddingTop: 48,
  },
  listScreen: {
    flex: 1,
    paddingTop: 52,
  },
  header: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'flex-end',
    paddingHorizontal: 20,
    paddingBottom: 12,
  },
  headerText: {
    flex: 1,
  },
  back: {
    color: '#0f6e56',
    fontSize: 16,
    fontWeight: '700',
  },
  section: {
    color: '#1c1915',
    fontSize: 16,
    fontWeight: '700',
    marginTop: 16,
  },
  brand: {
    color: '#0f6e56',
    fontSize: 15,
    fontWeight: '700',
    letterSpacing: 0.4,
  },
  brandSmall: {
    color: '#0f6e56',
    fontSize: 13,
    fontWeight: '700',
  },
  title: {
    color: '#1c1915',
    fontSize: 32,
    fontWeight: '700',
    marginTop: 4,
  },
  lead: {
    color: '#4a453d',
    fontSize: 16,
    lineHeight: 22,
    marginTop: 12,
    marginBottom: 24,
  },
  button: {
    backgroundColor: '#0f6e56',
    minHeight: 44,
    borderRadius: 8,
    alignItems: 'center',
    justifyContent: 'center',
    marginTop: 8,
  },
  buttonText: {
    color: '#f7f4ee',
    fontSize: 16,
    fontWeight: '700',
  },
  error: {
    color: '#8d2a1f',
    marginBottom: 12,
  },
  errorInset: {
    marginHorizontal: 20,
  },
  notice: {
    color: '#0f6e56',
    marginBottom: 12,
  },
  incidentMessage: {
    color: '#0f6e56',
    fontWeight: '700',
    marginTop: 8,
  },
  loader: {
    marginTop: 32,
  },
  actions: {
    marginTop: 8,
  },
  input: {
    backgroundColor: '#f4f1ea',
    borderRadius: 8,
    paddingHorizontal: 12,
    paddingVertical: 10,
    marginTop: 8,
    color: '#1c1915',
  },
  list: {
    paddingHorizontal: 20,
    paddingBottom: 24,
  },
  emptyWrap: {
    flexGrow: 1,
    justifyContent: 'center',
    paddingHorizontal: 28,
  },
  empty: {
    color: '#4a453d',
    fontSize: 16,
    textAlign: 'center',
  },
  card: {
    backgroundColor: '#fffdf8',
    borderRadius: 10,
    padding: 16,
    marginBottom: 12,
  },
  route: {
    color: '#1c1915',
    fontSize: 18,
    fontWeight: '700',
  },
  status: {
    color: '#0f6e56',
    marginTop: 6,
    fontWeight: '700',
  },
  meta: {
    color: '#4a453d',
    marginTop: 4,
  },
});
