import { StatusBar } from 'expo-status-bar';
import { manipulateAsync, SaveFormat } from 'expo-image-manipulator';
import * as ImagePicker from 'expo-image-picker';
import { useEffect, useState } from 'react';
import {
  ActivityIndicator,
  FlatList,
  Pressable,
  RefreshControl,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { DEMO_DRIVER_TOKEN, listAssignedTrips, sendTripEvent, uploadIncidentPhoto } from './src/api';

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
  const [trips, setTrips] = useState([]);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [sending, setSending] = useState(false);
  const [error, setError] = useState(null);
  const [notice, setNotice] = useState(null);

  async function load() {
    setError(null);
    setTrips(await listAssignedTrips(DEMO_DRIVER_TOKEN));
  }

  useEffect(() => {
    load()
      .catch((err) => setError(err.message || 'No se pudieron cargar los viajes.'))
      .finally(() => setLoading(false));
  }, []);

  async function refresh() {
    setRefreshing(true);
    setNotice(null);
    try {
      await load();
    } catch (err) {
      setError(err.message || 'No se pudieron cargar los viajes.');
    } finally {
      setRefreshing(false);
    }
  }

  async function register(trip, type, description, photoUri) {
    setSending(true);
    setError(null);
    setNotice(null);
    try {
      const result = await sendTripEvent(DEMO_DRIVER_TOKEN, trip, type, description, Boolean(photoUri));
      if (photoUri && result?.result !== 'REJECTED') {
        await uploadIncidentPhoto(DEMO_DRIVER_TOKEN, result.eventId, photoUri);
      }
      if (type === 'INCIDENT' && result?.result !== 'REJECTED') {
        setNotice('Incidente registrado');
      } else {
        const label = RESULT[result?.result] || result?.result || 'Listo';
        setNotice(result?.reason ? `${label}. ${result.reason}` : label);
      }
      await load();
      return result;
    } catch (err) {
      setError(err.message || 'No se pudo registrar el evento.');
      return null;
    } finally {
      setSending(false);
    }
  }

  return (
    <View style={styles.screen}>
      <StatusBar style="dark" />
      <TripList
        trips={trips}
        loading={loading}
        refreshing={refreshing}
        sending={sending}
        error={error}
        notice={notice}
        onRefresh={refresh}
        onRegister={register}
      />
    </View>
  );
}

function TripList({ trips, loading, refreshing, sending, error, notice, onRefresh, onRegister }) {
  return (
    <View style={styles.listScreen}>
      <View style={styles.header}>
        <View>
          <Text style={styles.brandSmall}>Carga.UY</Text>
          <Text style={styles.title}>Viajes asignados</Text>
          <Text style={styles.meta}>Chofer Juan Perez</Text>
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
          ListEmptyComponent={
            <Text style={styles.empty}>No tenés viajes asignados ni en curso.</Text>
          }
          renderItem={({ item }) => (
            <TripCard trip={item} sending={sending} onRegister={onRegister} />
          )}
        />
      )}
    </View>
  );
}

function TripCard({ trip, sending, onRegister }) {
  const [incident, setIncident] = useState('');
  const [photoUri, setPhotoUri] = useState(null);
  const [incidentMessage, setIncidentMessage] = useState(null);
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
    const result = await onRegister(trip, 'INCIDENT', text, photoUri);
    if (result?.result && result.result !== 'REJECTED') {
      setIncident('');
      setPhotoUri(null);
      setIncidentMessage('Incidente registrado');
    }
  }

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
      {trip.status === 'ASSIGNED' ? (
        <Pressable
          style={styles.button}
          disabled={sending}
          onPress={() => onRegister(trip, 'TRIP_STARTED')}
        >
          <Text style={styles.buttonText}>Iniciar viaje</Text>
        </Pressable>
      ) : null}
      {inProgress ? (
        <View style={styles.actions}>
          <TextInput
            style={styles.input}
            value={incident}
            onChangeText={setIncident}
            placeholder="Qué pasó???"
            placeholderTextColor="#8a8378"
          />
          <Pressable style={styles.button} disabled={sending} onPress={choosePhoto}>
            <Text style={styles.buttonText}>{photoUri ? 'Cambiar foto' : 'Elegir foto'}</Text>
          </Pressable>
          {photoUri ? <Text style={styles.meta}>Foto lista para enviar</Text> : null}
          <Pressable style={styles.button} disabled={sending} onPress={registerIncident}>
            <Text style={styles.buttonText}>Registrar incidente</Text>
          </Pressable>
          {incidentMessage ? <Text style={styles.incidentMessage}>{incidentMessage}</Text> : null}
        </View>
      ) : null}
    </View>
  );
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
  leave: {
    color: '#0f6e56',
    fontWeight: '700',
    paddingBottom: 6,
  },
});
