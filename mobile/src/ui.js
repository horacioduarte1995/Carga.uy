import { manipulateAsync, SaveFormat } from 'expo-image-manipulator';
import * as ImagePicker from 'expo-image-picker';
import { useState } from 'react';
import {
  ActivityIndicator,
  Image,
  Platform,
  Pressable,
  RefreshControl,
  ScrollView,
  StatusBar,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { RouteMap } from './RouteMap';

const TOP = Platform.OS === 'android' ? (StatusBar.currentHeight ?? 0) : 44;

const INCIDENTS = [
  'Pinchadura',
  'Falla mecánica',
  'Accidente',
  'Ruta cortada',
  'Problema con la carga',
  'Otro',
];

const WEEKDAYS = ['domingo', 'lunes', 'martes', 'miércoles', 'jueves', 'viernes', 'sábado'];

export function LoginScreen({ busy, error, notice, onLogin }) {
  const bottom = useSafeAreaInsets().bottom;
  return (
    <View style={[styles.login, { paddingBottom: Math.max(bottom, 16) + 12 }]}>
      <View style={styles.brandRow}>
        <TruckMark />
        <Text style={styles.brand}>carga.uy</Text>
        <Text style={styles.badge}>Chofer</Text>
      </View>
      <View style={styles.loginBody}>
        <RouteMark />
        <Text style={styles.loginTitle}>Bienvenido chofer</Text>
      </View>
      <View style={styles.loginActions}>
        {error ? <Text style={styles.loginError}>{error}</Text> : null}
        {notice ? <Text style={styles.loginNotice}>{notice}</Text> : null}
        <Pressable style={styles.loginButton} disabled={busy} onPress={onLogin}>
          <Text style={styles.loginArrow}>→</Text>
          <Text style={styles.loginButtonText}>{busy ? 'Esperando…' : 'Ingresar'}</Text>
        </Pressable>
        <Text style={styles.loginHint}>
          ¿No ves tus viajes después de ingresar? Pedile a tu empresa que te asocie como chofer.
        </Text>
      </View>
    </View>
  );
}

export function TripListScreen({
  trips,
  driverName,
  pendingCount,
  syncedAt,
  online,
  loading,
  refreshing,
  error,
  notice,
  onRefresh,
  onOpen,
  onLogout,
}) {
  const bottom = useSafeAreaInsets().bottom;
  const [accountOpen, setAccountOpen] = useState(false);
  const groups = splitTrips(trips);
  const banner = pendingCount > 0
    ? `${pendingCount === 1 ? '1 registro guardado' : `${pendingCount} registros guardados`} en el teléfono.`
    : `Todo enviado.${syncedAt ? ` Última sincronización: ${ago(syncedAt)}.` : ''}`;
  return (
    <View style={styles.screen}>
      <View style={styles.header}>
        <Text style={[styles.headerTitle, styles.listTitle]}>Mis viajes</Text>
        <Pressable
          style={styles.avatar}
          accessibilityLabel={driverName ? `Mi cuenta, ${driverName}` : 'Mi cuenta'}
          onPress={() => setAccountOpen((open) => !open)}
        >
          <Text style={styles.avatarText}>{initials(driverName)}</Text>
        </Pressable>
      </View>
      {accountOpen ? (
        <View style={styles.accountLayer}>
          <Pressable style={styles.accountBackdrop} onPress={() => setAccountOpen(false)} />
          <View style={styles.accountMenu}>
            <Text style={styles.accountName}>{driverName || 'Chofer'}</Text>
            <Pressable onPress={onLogout}>
              <Text style={styles.accountLogout}>Cerrar sesión</Text>
            </Pressable>
          </View>
        </View>
      ) : null}
      <View style={[styles.banner, pendingCount > 0 || !online ? styles.bannerWarn : styles.bannerOk]}>
        <Text style={[styles.bannerMark, pendingCount > 0 || !online ? styles.bannerWarnText : styles.bannerOkText]}>
          {pendingCount > 0 || !online ? '!' : '✓'}
        </Text>
        <Text style={[styles.bannerText, pendingCount > 0 || !online ? styles.bannerWarnText : styles.bannerOkText]}>
          {!online && pendingCount === 0 ? 'Sin señal. Las guías siguen en el teléfono.' : banner}
        </Text>
      </View>
      {error ? <Text style={styles.error}>{error}</Text> : null}
      {notice ? <Text style={styles.notice}>{notice}</Text> : null}
      {loading ? (
        <ActivityIndicator color="#163E63" style={styles.loader} />
      ) : (
        <ScrollView
          contentContainerStyle={[
            trips.length === 0 ? styles.emptyWrap : styles.main,
            { paddingBottom: Math.max(bottom, 16) + 24 },
          ]}
          refreshControl={<RefreshControl refreshing={refreshing} onRefresh={onRefresh} tintColor="#163E63" />}
        >
          {trips.length === 0 ? <Text style={styles.empty}>No tenés viajes asignados ni en curso.</Text> : null}
          <TripGroup title="Hoy" trips={groups.hoy} featured onOpen={onOpen} />
          <TripGroup title="Próximos" trips={groups.proximos} onOpen={onOpen} />
          <TripGroup title="Finalizados" trips={groups.finalizados} onOpen={onOpen} />
        </ScrollView>
      )}
    </View>
  );
}

function TripGroup({ title, trips, featured, onOpen }) {
  if (trips.length === 0) {
    return null;
  }
  return (
    <View style={styles.group}>
      <Text style={styles.section}>{title}</Text>
      {trips.map((trip) => (
        featured
          ? <FeaturedTrip key={trip.tripId} trip={trip} onOpen={onOpen} />
          : <CompactTrip key={trip.tripId} trip={trip} onOpen={onOpen} />
      ))}
    </View>
  );
}

function FeaturedTrip({ trip, onOpen }) {
  return (
    <Pressable style={styles.featured} onPress={() => onOpen(trip)}>
      <View style={styles.cardTop}>
        <Text style={styles.guide}>Guía {trip.tripId}</Text>
        <StatusPill status={trip.status} />
      </View>
      <RouteEnds origin={trip.origin} destination={trip.destination} />
      <View style={styles.chips}>
        {cargoChip(trip) ? <Text style={styles.chip}>{cargoChip(trip)}</Text> : null}
        {trip.vehicle?.licensePlate ? <Text style={styles.chip}>Camión {trip.vehicle.licensePlate}</Text> : null}
      </View>
      <View style={styles.cardFoot}>
        <Text style={styles.saved}>↓ Disponible sin señal</Text>
        <Text style={styles.link}>Ver viaje ›</Text>
      </View>
    </Pressable>
  );
}

function CompactTrip({ trip, onOpen }) {
  return (
    <Pressable style={styles.compact} onPress={() => onOpen(trip)}>
      <View style={styles.compactText}>
        <Text style={styles.compactTitle}>{trip.origin} a {trip.destination}</Text>
        <Text style={styles.muted}>{[formatDay(tripDay(trip)), cargoChip(trip)].filter(Boolean).join('. ')}</Text>
      </View>
      <StatusPill status={trip.status} />
    </Pressable>
  );
}

export function TripDetailScreen({ trip, sending, error, notice, onBack, onStart }) {
  const bottom = useSafeAreaInsets().bottom;
  const assigned = trip.status === 'ASSIGNED';
  return (
    <View style={styles.screen}>
      <View style={styles.header}>
        <Pressable style={styles.iconButton} onPress={onBack} accessibilityLabel="Volver a mis viajes">
          <Text style={styles.iconButtonText}>‹</Text>
        </Pressable>
        <View style={styles.headerText}>
          <Text style={styles.headerTitle}>Guía {trip.tripId}</Text>
          <Text style={styles.headerMeta}>{formatDay(tripDay(trip))}</Text>
        </View>
      </View>
      <ScrollView contentContainerStyle={[styles.main, assigned ? null : { paddingBottom: Math.max(bottom, 16) + 24 }]}>
        {error ? <Text style={styles.error}> {error}</Text> : null}
        {notice ? <Text style={styles.notice}>{notice}</Text> : null}
        <View style={styles.mapBox}>
          <RouteMap plannedRoute={trip.plannedRoute} />
          <Text style={styles.mapTag}>Ruta prevista</Text>
        </View>
        <View style={styles.panel}>
          <RouteEnds
            origin={trip.origin}
            destination={trip.destination}
            originAddress={trip.originAddress}
            destinationAddress={trip.destinationAddress}
            labeled
          />
        </View>
        <View style={styles.grid}>
          <GridCell label="Rubro" value={trip.clientIndustry || '—'} edge />
          <GridCell label="Tipo de carga" value={trip.cargoType || '—'} />
          <GridCell label="Volumen" value={volume(trip)} edge bottom />
          <GridCell label="Camión" value={trip.vehicle?.licensePlate || 'sin matrícula'} hint={capacity(trip)} bottom />
        </View>
        <Text style={styles.savedNote}>↓ La guía está guardada en el teléfono: podés iniciar el viaje aunque no tengas señal.</Text>
      </ScrollView>
      {assigned ? (
        <View style={[styles.footer, { paddingBottom: Math.max(bottom, 16) + 8 }]}>
          <Pressable style={styles.goldButton} disabled={sending} onPress={onStart}>
            <Text style={styles.goldButtonText}>{sending ? 'Guardando…' : '▶  Iniciar viaje'}</Text>
          </Pressable>
        </View>
      ) : null}
    </View>
  );
}

export function TripCourseScreen({ trip, events, online, sending, error, notice, onBack, onPartial, onIncident, onFinish }) {
  const bottom = useSafeAreaInsets().bottom;
  const [asking, setAsking] = useState(false);
  const pending = events.filter((event) => !event.synced);
  const started = events.find((event) => event.type === 'TRIP_STARTED');
  return (
    <View style={styles.screen}>
      <View style={styles.header}>
        <Pressable style={styles.iconButton} onPress={onBack} accessibilityLabel="Volver a mis viajes">
          <Text style={styles.iconButtonText}>‹</Text>
        </Pressable>
        <View style={styles.headerText}>
          <Text style={styles.headerTitle}>{trip.origin} a {trip.destination}</Text>
          <Text style={styles.headerMeta}>
            {started ? `En curso desde las ${clock(started.occurredAt)}` : 'En curso'}
          </Text>
        </View>
      </View>
      {pending.length > 0 || !online ? (
        <View style={[styles.banner, styles.bannerWarn]}>
          <Text style={[styles.bannerMark, styles.bannerWarnText]}>!</Text>
          <Text style={[styles.bannerText, styles.bannerWarnText]}>
            <Text style={styles.bannerStrong}>{online ? 'Pendiente de enviar' : 'Sin señal'}{'\n'}</Text>
            {pending.length === 0
              ? 'Las guías siguen en el teléfono.'
              : pending.length === 1
                ? '1 registro guardado en el teléfono. Se envía solo cuando vuelva la conexión.'
                : `${pending.length} registros guardados en el teléfono. Se envían solos cuando vuelva la conexión.`}
          </Text>
        </View>
      ) : null}
      <ScrollView contentContainerStyle={styles.main}>
        {error ? <Text style={styles.error}>{error}</Text> : null}
        {notice ? <Text style={styles.notice}>{notice}</Text> : null}
        <Text style={styles.section}>Registro del viaje</Text>
        {events.length === 0 ? <Text style={styles.muted}>Todavía no hay registros en este viaje.</Text> : null}
        {events.map((event, index) => (
          <View key={event.id} style={styles.eventRow}>
            <View style={styles.eventRail}>
              <View style={[styles.eventDot, index === events.length - 1 ? styles.eventDotLast : null]} />
              {index < events.length - 1 ? <View style={styles.eventLine} /> : null}
            </View>
            <View style={styles.eventBody}>
              <View style={styles.eventCopy}>
                <Text style={styles.eventTitle}>{eventTitle(event)}</Text>
                <Text style={styles.muted}>{clock(event.occurredAt)}{event.hasPhoto ? ', con foto' : ''}</Text>
              </View>
              <Text style={[styles.pill, event.synced ? styles.pillSent : styles.pillWait]}>
                {event.synced ? '✓ Enviado' : '○ Sin enviar'}
              </Text>
            </View>
          </View>
        ))}
        <Text style={[styles.section, styles.sectionGap]}>Registrar</Text>
        <View style={styles.actionGrid}>
          <Pressable style={styles.actionCard} disabled={sending} onPress={() => setAsking(true)}>
            <Text style={styles.actionIcon}>≡</Text>
            <Text style={styles.actionLabel}>Carga o descarga parcial</Text>
          </Pressable>
          <Pressable style={styles.actionCard} disabled={sending} onPress={onIncident}>
            <Text style={styles.actionIcon}>!</Text>
            <Text style={styles.actionLabel}>Reportar incidente</Text>
          </Pressable>
        </View>
      </ScrollView>
      <View style={[styles.footer, { paddingBottom: Math.max(bottom, 16) + 8 }]}>
        <Pressable style={styles.navyButton} disabled={sending} onPress={onFinish}>
          <Text style={styles.navyButtonText}>{sending ? 'Guardando…' : 'Finalizar viaje'}</Text>
        </Pressable>
      </View>
      {asking ? (
        <View style={styles.sheetWrap}>
          <Pressable style={styles.sheetBackdrop} onPress={() => setAsking(false)} />
          <View style={[styles.sheet, { paddingBottom: Math.max(bottom, 16) + 12 }]}>
            <Text style={styles.sheetTitle}>Carga o descarga parcial</Text>
            <Pressable style={styles.goldButton} disabled={sending} onPress={() => { setAsking(false); onPartial('PARTIAL_LOAD'); }}>
              <Text style={styles.goldButtonText}>Carga parcial</Text>
            </Pressable>
            <Pressable style={styles.navyButton} disabled={sending} onPress={() => { setAsking(false); onPartial('PARTIAL_UNLOAD'); }}>
              <Text style={styles.navyButtonText}>Descarga parcial</Text>
            </Pressable>
            <Pressable onPress={() => setAsking(false)}>
              <Text style={styles.cancel}>Cancelar</Text>
            </Pressable>
          </View>
        </View>
      ) : null}
    </View>
  );
}

export function IncidentScreen({ sending, error, onBack, onSave }) {
  const bottom = useSafeAreaInsets().bottom;
  const [type, setType] = useState(INCIDENTS[0]);
  const [detail, setDetail] = useState('');
  const [photoUri, setPhotoUri] = useState(null);
  const [message, setMessage] = useState(null);

  async function takePhoto() {
    setMessage(null);
    const camera = await ImagePicker.requestCameraPermissionsAsync();
    const picked = camera.granted
      ? await ImagePicker.launchCameraAsync({ mediaTypes: ['images'], quality: 0.7 })
      : await pickFromLibrary();
    if (!picked || picked.canceled || !picked.assets?.[0]) {
      return;
    }
    const jpeg = await manipulateAsync(picked.assets[0].uri, [], { compress: 0.7, format: SaveFormat.JPEG });
    setPhotoUri(jpeg.uri);
  }

  async function pickFromLibrary() {
    const library = await ImagePicker.requestMediaLibraryPermissionsAsync();
    if (!library.granted) {
      setMessage('Hace falta permiso para sacar una foto.');
      return null;
    }
    return ImagePicker.launchImageLibraryAsync({ mediaTypes: ['images'], quality: 0.7 });
  }

  return (
    <View style={styles.screen}>
      <View style={styles.header}>
        <Pressable style={styles.iconButton} disabled={sending} onPress={onBack} accessibilityLabel="Cancelar y volver al viaje">
          <Text style={styles.iconButtonText}>×</Text>
        </Pressable>
        <Text style={styles.headerTitle}>Reportar incidente</Text>
      </View>
      <ScrollView contentContainerStyle={styles.main} keyboardShouldPersistTaps="handled">
        {error ? <Text style={styles.error}>{error}</Text> : null}
        <Text style={styles.fieldLabel}>¿Qué pasó?</Text>
        <View style={styles.choiceGrid}>
          {INCIDENTS.map((item) => {
            const selected = item === type;
            return (
              <Pressable key={item} style={[styles.choice, selected ? styles.choiceOn : null]} onPress={() => setType(item)}>
                <Text style={[styles.choiceText, selected ? styles.choiceTextOn : null]}>{item}</Text>
              </Pressable>
            );
          })}
        </View>
        <Text style={styles.fieldLabel}>Detalle <Text style={styles.optional}>(opcional)</Text></Text>
        <TextInput
          style={styles.area}
          value={detail}
          onChangeText={setDetail}
          placeholder="Contá brevemente qué pasó"
          placeholderTextColor="#4F5B67"
          multiline
          editable={!sending}
        />
        <Text style={styles.fieldLabel}>Foto <Text style={styles.optional}>(opcional)</Text></Text>
        <View style={styles.photoRow}>
          {photoUri ? (
            <Image source={{ uri: photoUri }} style={styles.photo} />
          ) : (
            <View style={styles.photoEmpty}><Text style={styles.muted}>Sin foto</Text></View>
          )}
          <Pressable style={styles.photoButton} disabled={sending} onPress={takePhoto}>
            <Text style={styles.photoButtonText}>{photoUri ? 'Sacar otra foto' : 'Sacar foto'}</Text>
          </Pressable>
        </View>
        {message ? <Text style={styles.notice}>{message}</Text> : null}
        <Text style={styles.hint}>
          Se guarda con la hora de ahora. Si no hay señal, queda en el teléfono y se envía después; la foto se reintenta por separado.
        </Text>
      </ScrollView>
      <View style={[styles.footer, { paddingBottom: Math.max(bottom, 16) + 8 }]}>
        <Pressable style={styles.goldButton} disabled={sending} onPress={() => onSave(type, detail, photoUri)}>
          <Text style={styles.goldButtonText}>{sending ? 'Guardando…' : 'Guardar incidente'}</Text>
        </Pressable>
      </View>
    </View>
  );
}

function RouteEnds({ origin, destination, originAddress, destinationAddress, labeled }) {
  return (
    <View style={styles.ends}>
      <View style={styles.rail}>
        <View style={styles.railStart} />
        <View style={styles.railLine} />
        <View style={styles.railEnd} />
      </View>
      <View style={styles.endCopy}>
        <View>
          {labeled ? <Text style={styles.muted}>Origen</Text> : null}
          <Text style={styles.place}>{origin || 'Origen'}</Text>
          {labeled && originAddress ? <Text style={styles.muted}>{originAddress}</Text> : null}
        </View>
        <View>
          {labeled ? <Text style={styles.muted}>Destino</Text> : null}
          <Text style={styles.place}>{destination || 'Destino'}</Text>
          {labeled && destinationAddress ? <Text style={styles.muted}>{destinationAddress}</Text> : null}
        </View>
      </View>
    </View>
  );
}

function GridCell({ label, value, hint, edge, bottom }) {
  return (
    <View style={[styles.cell, edge ? styles.cellEdge : null, bottom ? null : styles.cellBottom]}>
      <Text style={styles.muted}>{label}</Text>
      <Text style={styles.cellValue}>{value}</Text>
      {hint ? <Text style={styles.muted}>{hint}</Text> : null}
    </View>
  );
}

function StatusPill({ status }) {
  const finished = status === 'FINISHED';
  const moving = status === 'IN_PROGRESS';
  const label = finished ? 'Finalizado' : moving ? 'En curso' : 'Asignado';
  return <Text style={[styles.pill, finished || moving ? styles.pillSent : styles.pillAssigned]}>{label}</Text>;
}

function splitTrips(trips) {
  const today = localIso();
  const hoy = [];
  const proximos = [];
  const finalizados = [];
  for (const trip of trips) {
    if (trip.status === 'FINISHED') {
      finalizados.push(trip);
    } else if (trip.status === 'IN_PROGRESS' || tripDay(trip) <= today) {
      hoy.push(trip);
    } else {
      proximos.push(trip);
    }
  }
  return { hoy, proximos, finalizados };
}

function tripDay(trip) {
  const value = String(trip.scheduledDate || '');
  if (/^\d{4}-\d{2}-\d{2}/.test(value)) {
    return value.slice(0, 10);
  }
  const parsed = new Date(value);
  return Number.isNaN(parsed.getTime()) ? '' : localIso(parsed);
}

function localIso(date = new Date()) {
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${date.getFullYear()}-${month}-${day}`;
}

function formatDay(iso) {
  if (!iso) {
    return '';
  }
  const [year, month, day] = iso.split('-').map(Number);
  const date = new Date(year, month - 1, day);
  return `${WEEKDAYS[date.getDay()]} ${String(day).padStart(2, '0')}/${String(month).padStart(2, '0')}`;
}

function cargoChip(trip) {
  const type = trip.cargoType || '';
  const amount = tonnes(trip.cargoVolume);
  return [type, amount ? `${amount} t` : ''].filter(Boolean).join(', ');
}

function volume(trip) {
  const amount = tonnes(trip.cargoVolume);
  return amount ? `${amount} toneladas` : '—';
}

function capacity(trip) {
  const amount = tonnes(trip.vehicle?.loadCapacityKg);
  return amount ? `Capacidad ${amount} t` : '';
}

// El central guarda kilos. La pantalla muestra toneladas, igual que la web.
function tonnes(kg) {
  const number = Number(kg);
  if (!Number.isFinite(number) || number <= 0) {
    return '';
  }
  const value = Math.round((number / 1000) * 1000) / 1000;
  return String(value);
}

function initials(name) {
  const parts = String(name || '').trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) {
    return '';
  }
  const first = parts[0].charAt(0);
  const last = parts.length > 1 ? parts[parts.length - 1].charAt(0) : '';
  return `${first}${last}`.toLocaleUpperCase('es');
}

function clock(value) {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return '';
  }
  return `${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`;
}

function ago(date) {
  const minutes = Math.round((Date.now() - date.getTime()) / 60000);
  if (minutes < 1) {
    return 'hace un momento';
  }
  if (minutes === 1) {
    return 'hace 1 min';
  }
  return `hace ${minutes} min`;
}

function TruckMark() {
  return (
    <View style={styles.truck}>
      <View style={styles.truckCargo} />
      <View style={styles.truckWindow} />
      <View style={styles.truckCab} />
      <View style={styles.truckWindshield} />
      <View style={[styles.wheel, styles.wheelLeft]} />
      <View style={[styles.wheel, styles.wheelRight]} />
    </View>
  );
}

function RouteMark() {
  const [width, setWidth] = useState(0);
  const height = 132;
  const start = { x: 12, y: height - 14 };
  const end = { x: Math.max(width - 16, start.x + 40), y: 16 };
  const control = { x: width * 0.38, y: 6 };
  const steps = 16;
  const points = [];
  for (let index = 0; index <= steps; index += 1) {
    const t = index / steps;
    points.push({
      x: (1 - t) * (1 - t) * start.x + 2 * (1 - t) * t * control.x + t * t * end.x,
      y: (1 - t) * (1 - t) * start.y + 2 * (1 - t) * t * control.y + t * t * end.y,
    });
  }
  return (
    <View style={{ height }} onLayout={(event) => setWidth(event.nativeEvent.layout.width)}>
      {width > 0 ? points.slice(0, -1).map((point, index) => {
        if (index % 2 === 1) {
          return null;
        }
        const next = points[index + 1];
        const dx = next.x - point.x;
        const dy = next.y - point.y;
        const length = Math.hypot(dx, dy);
        const midX = (point.x + next.x) / 2;
        const midY = (point.y + next.y) / 2;
        return (
          <View
            key={index}
            style={{
              position: 'absolute',
              left: midX - length / 2,
              top: midY - 2,
              width: length,
              height: 4,
              borderRadius: 2,
              backgroundColor: '#F2B705',
              transform: [{ rotate: `${Math.atan2(dy, dx) * (180 / Math.PI)}deg` }],
            }}
          />
        );
      }) : null}
      <View style={[styles.routeDot, styles.routeDotStart, { left: start.x - 7, top: start.y - 7 }]} />
      {width > 0 ? <View style={[styles.routeDot, styles.routeDotEnd, { left: end.x - 7, top: end.y - 7 }]} /> : null}
    </View>
  );
}

function eventTitle(event) {
  if (event.type === 'TRIP_STARTED') {
    return 'Inicio del viaje';
  }
  if (event.type === 'PARTIAL_LOAD') {
    return 'Carga parcial';
  }
  if (event.type === 'PARTIAL_UNLOAD') {
    return 'Descarga parcial';
  }
  if (event.type === 'INCIDENT') {
    return `Incidente: ${event.description || 'en ruta'}`;
  }
  if (event.type === 'TRIP_FINISHED') {
    return 'Fin del viaje';
  }
  return event.type;
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: '#F5F6F3' },
  login: {
    flex: 1,
    backgroundColor: '#10263B',
    paddingTop: TOP + 16,
    paddingHorizontal: 28,
    paddingBottom: 28,
  },
  brandRow: { flexDirection: 'row', alignItems: 'center', gap: 10 },
  truck: { width: 36, height: 28 },
  truckCargo: {
    position: 'absolute',
    left: 0,
    top: 3,
    width: 18,
    height: 14,
    borderWidth: 2,
    borderColor: '#F2B705',
    borderRadius: 2,
  },
  truckWindow: {
    position: 'absolute',
    left: 3,
    top: 6,
    width: 6,
    height: 4,
    backgroundColor: '#F2B705',
    borderRadius: 1,
  },
  truckCab: {
    position: 'absolute',
    left: 17,
    top: 7,
    width: 15,
    height: 10,
    borderWidth: 2,
    borderColor: '#F2B705',
    borderTopRightRadius: 7,
    borderBottomRightRadius: 2,
  },
  truckWindshield: {
    position: 'absolute',
    left: 24,
    top: 9,
    width: 5,
    height: 4,
    backgroundColor: '#F2B705',
    borderRadius: 1,
  },
  wheel: {
    position: 'absolute',
    bottom: 0,
    width: 8,
    height: 8,
    borderRadius: 4,
    borderWidth: 2,
    borderColor: '#F2B705',
    backgroundColor: '#10263B',
  },
  wheelLeft: { left: 3 },
  wheelRight: { left: 22 },
  brand: { color: '#FFFFFF', fontSize: 24, fontWeight: '800' },
  badge: {
    color: '#10263B',
    backgroundColor: '#F2B705',
    fontWeight: '700',
    fontSize: 14,
    borderRadius: 6,
    paddingHorizontal: 8,
    paddingVertical: 2,
    overflow: 'hidden',
  },
  loginBody: { flex: 1, justifyContent: 'center', gap: 16 },
  routeDot: { position: 'absolute', width: 14, height: 14, borderRadius: 7 },
  routeDotStart: { backgroundColor: '#FFFFFF' },
  routeDotEnd: { backgroundColor: '#F2B705' },
  loginTitle: { color: '#FFFFFF', fontSize: 40, lineHeight: 42, fontWeight: '800' },
  loginActions: { gap: 14 },
  loginButton: {
    minHeight: 60,
    borderRadius: 12,
    backgroundColor: '#FFFFFF',
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 10,
  },
  loginArrow: { color: '#163E63', fontSize: 20, fontWeight: '800' },
  loginButtonText: { color: '#163E63', fontSize: 18, fontWeight: '800' },
  loginHint: { color: '#C9D6E3', fontSize: 14, textAlign: 'center' },
  loginError: { color: '#FFB4A8', textAlign: 'center' },
  loginNotice: { color: '#F2B705', textAlign: 'center' },
  header: {
    backgroundColor: '#163E63',
    borderBottomWidth: 4,
    borderBottomColor: '#F2B705',
    paddingTop: TOP + 8,
    paddingBottom: 10,
    paddingHorizontal: 8,
    minHeight: 68,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
  },
  headerText: { flex: 1 },
  headerTitle: { flex: 1, color: '#FFFFFF', fontSize: 22, fontWeight: '800', paddingHorizontal: 8 },
  listTitle: { fontSize: 26 },
  headerMeta: { color: '#C9D6E3', fontSize: 13, paddingHorizontal: 8 },
  iconButton: { width: 48, height: 48, borderRadius: 10, alignItems: 'center', justifyContent: 'center' },
  iconButtonText: { color: '#FFFFFF', fontSize: 32, lineHeight: 34, fontWeight: '400' },
  avatar: {
    width: 44,
    height: 44,
    borderRadius: 22,
    borderWidth: 2,
    borderColor: '#F2B705',
    backgroundColor: '#10263B',
    alignItems: 'center',
    justifyContent: 'center',
    marginRight: 8,
  },
  avatarText: { color: '#FFFFFF', fontSize: 15, fontWeight: '700' },
  accountLayer: { ...StyleSheet.absoluteFill, zIndex: 20 },
  accountBackdrop: { ...StyleSheet.absoluteFill },
  accountMenu: {
    position: 'absolute',
    top: TOP + 62,
    right: 12,
    backgroundColor: '#FFFFFF',
    borderRadius: 12,
    paddingVertical: 12,
    paddingHorizontal: 16,
    gap: 8,
    minWidth: 180,
    elevation: 6,
  },
  accountName: { color: '#10263B', fontWeight: '800' },
  accountLogout: { color: '#163E63', fontWeight: '700' },
  banner: { flexDirection: 'row', alignItems: 'center', gap: 8, paddingHorizontal: 16, paddingVertical: 10 },
  bannerOk: { backgroundColor: '#E3F1E8' },
  bannerWarn: { backgroundColor: '#FFF4D6' },
  bannerMark: { fontSize: 16, fontWeight: '800' },
  bannerText: { flex: 1, fontSize: 14, fontWeight: '600' },
  bannerStrong: { fontWeight: '800' },
  bannerOkText: { color: '#1D5A36' },
  bannerWarnText: { color: '#5C4300' },
  main: { padding: 16, paddingBottom: 28, gap: 14 },
  emptyWrap: { flexGrow: 1, justifyContent: 'center', padding: 28 },
  empty: { color: '#4F5B67', fontSize: 16, textAlign: 'center' },
  loader: { marginTop: 32 },
  error: { color: '#8D2A1F', marginHorizontal: 16, marginTop: 8 },
  notice: { color: '#1D5A36', marginHorizontal: 16, marginTop: 8 },
  group: { gap: 10 },
  section: { color: '#4F5B67', fontSize: 14, fontWeight: '700', letterSpacing: 0.6, textTransform: 'uppercase' },
  sectionGap: { marginTop: 8 },
  featured: {
    backgroundColor: '#FFFFFF',
    borderWidth: 2,
    borderColor: '#163E63',
    borderRadius: 14,
    padding: 18,
    gap: 14,
  },
  cardTop: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  guide: { color: '#4F5B67', fontSize: 14, fontWeight: '700' },
  ends: { flexDirection: 'row', gap: 12 },
  rail: { alignItems: 'center', paddingTop: 6 },
  railStart: { width: 12, height: 12, borderRadius: 6, borderWidth: 3, borderColor: '#163E63' },
  railLine: { width: 2, flex: 1, minHeight: 26, backgroundColor: '#9FB6CC' },
  railEnd: { width: 12, height: 12, borderRadius: 6, backgroundColor: '#E0A800' },
  endCopy: { flex: 1, gap: 14 },
  place: { color: '#10263B', fontSize: 22, fontWeight: '800' },
  muted: { color: '#4F5B67', fontSize: 14 },
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  chip: { backgroundColor: '#EEF1F3', color: '#10263B', borderRadius: 6, paddingHorizontal: 10, paddingVertical: 4, overflow: 'hidden' },
  cardFoot: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    borderTopWidth: 1,
    borderTopColor: '#E3E7EA',
    paddingTop: 12,
  },
  saved: { color: '#1D5A36', fontWeight: '600', fontSize: 14 },
  link: { color: '#163E63', fontWeight: '800' },
  compact: {
    backgroundColor: '#FFFFFF',
    borderWidth: 1,
    borderColor: '#D9DEE2',
    borderRadius: 12,
    minHeight: 64,
    paddingHorizontal: 16,
    paddingVertical: 14,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 12,
  },
  compactText: { flex: 1 },
  compactTitle: { color: '#10263B', fontWeight: '700' },
  pill: { borderRadius: 999, overflow: 'hidden', paddingHorizontal: 10, paddingVertical: 3, fontSize: 13, fontWeight: '700' },
  pillAssigned: { backgroundColor: '#FFE7A3', color: '#4A3600' },
  pillSent: { backgroundColor: '#E3F1E8', color: '#1D5A36' },
  pillWait: { backgroundColor: '#FFF4D6', color: '#5C4300' },
  mapBox: { height: 150, borderRadius: 14, overflow: 'hidden', borderWidth: 1, borderColor: '#D9DEE2', backgroundColor: '#E6ECE4' },
  mapTag: {
    position: 'absolute',
    right: 10,
    bottom: 10,
    backgroundColor: '#FFFFFF',
    borderRadius: 6,
    paddingHorizontal: 8,
    paddingVertical: 3,
    fontSize: 12,
    fontWeight: '600',
    color: '#10263B',
    overflow: 'hidden',
  },
  panel: { backgroundColor: '#FFFFFF', borderWidth: 1, borderColor: '#D9DEE2', borderRadius: 14, padding: 16 },
  grid: { flexDirection: 'row', flexWrap: 'wrap', backgroundColor: '#FFFFFF', borderWidth: 1, borderColor: '#D9DEE2', borderRadius: 14, overflow: 'hidden' },
  cell: { width: '50%', paddingHorizontal: 16, paddingVertical: 12 },
  cellEdge: { borderRightWidth: 1, borderRightColor: '#E3E7EA' },
  cellBottom: { borderBottomWidth: 1, borderBottomColor: '#E3E7EA' },
  cellValue: { color: '#10263B', fontWeight: '700' },
  savedNote: { color: '#1D5A36', fontSize: 14 },
  footer: { paddingHorizontal: 16, paddingTop: 12, paddingBottom: 20, backgroundColor: '#FFFFFF', borderTopWidth: 1, borderTopColor: '#D9DEE2' },
  goldButton: { minHeight: 60, borderRadius: 12, backgroundColor: '#F2B705', alignItems: 'center', justifyContent: 'center' },
  goldButtonText: { color: '#10263B', fontSize: 19, fontWeight: '800' },
  navyButton: { minHeight: 56, borderRadius: 12, backgroundColor: '#163E63', alignItems: 'center', justifyContent: 'center' },
  navyButtonText: { color: '#FFFFFF', fontSize: 18, fontWeight: '800' },
  eventRow: { flexDirection: 'row', gap: 12 },
  eventRail: { alignItems: 'center', width: 14 },
  eventDot: { width: 14, height: 14, borderRadius: 7, backgroundColor: '#163E63', marginTop: 4 },
  eventDotLast: { backgroundColor: '#E0A800' },
  eventLine: { width: 2, flex: 1, backgroundColor: '#C9D3DC', minHeight: 18 },
  eventBody: { flex: 1, flexDirection: 'row', justifyContent: 'space-between', gap: 8, paddingBottom: 14 },
  eventCopy: { flex: 1 },
  eventTitle: { color: '#10263B', fontWeight: '700' },
  actionGrid: { flexDirection: 'row', gap: 10 },
  actionCard: {
    flex: 1,
    minHeight: 108,
    padding: 14,
    borderRadius: 14,
    backgroundColor: '#FFFFFF',
    borderWidth: 2,
    borderColor: '#163E63',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 10,
  },
  actionIcon: { color: '#163E63', fontSize: 28, fontWeight: '800', textAlign: 'center' },
  actionLabel: { color: '#10263B', fontWeight: '800', textAlign: 'center' },
  sheetWrap: { ...StyleSheet.absoluteFill, justifyContent: 'flex-end' },
  sheetBackdrop: { ...StyleSheet.absoluteFill, backgroundColor: 'rgba(16, 38, 59, 0.45)' },
  sheet: { backgroundColor: '#FFFFFF', borderTopLeftRadius: 16, borderTopRightRadius: 16, padding: 16, gap: 10, paddingBottom: 28 },
  sheetTitle: { color: '#10263B', fontSize: 18, fontWeight: '800', marginBottom: 4 },
  cancel: { color: '#163E63', fontWeight: '700', textAlign: 'center', paddingVertical: 8 },
  fieldLabel: { color: '#10263B', fontSize: 17, fontWeight: '800' },
  optional: { color: '#4F5B67', fontWeight: '400', fontSize: 15 },
  choiceGrid: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  choice: {
    width: '47%',
    minHeight: 52,
    borderRadius: 10,
    borderWidth: 2,
    borderColor: '#B7C0C8',
    backgroundColor: '#FFFFFF',
    justifyContent: 'center',
    paddingHorizontal: 12,
  },
  choiceOn: { backgroundColor: '#163E63', borderColor: '#163E63' },
  choiceText: { color: '#10263B', fontWeight: '600' },
  choiceTextOn: { color: '#FFFFFF', fontWeight: '700' },
  area: {
    minHeight: 88,
    borderWidth: 1,
    borderColor: '#B7C0C8',
    borderRadius: 10,
    backgroundColor: '#FFFFFF',
    padding: 12,
    color: '#10263B',
    textAlignVertical: 'top',
  },
  photoRow: { flexDirection: 'row', gap: 10 },
  photo: { width: 96, height: 96, borderRadius: 10 },
  photoEmpty: { width: 96, height: 96, borderRadius: 10, backgroundColor: '#E9EDF0', alignItems: 'center', justifyContent: 'center' },
  photoButton: {
    flex: 1,
    minHeight: 96,
    borderRadius: 10,
    borderWidth: 2,
    borderStyle: 'dashed',
    borderColor: '#9FB6CC',
    backgroundColor: '#FFFFFF',
    alignItems: 'center',
    justifyContent: 'center',
  },
  photoButtonText: { color: '#163E63', fontWeight: '700' },
  hint: { color: '#4F5B67', fontSize: 14 },
});
