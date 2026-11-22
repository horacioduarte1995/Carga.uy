const CONFIRMED = new Set(['APPLIED', 'DUPLICATE', 'CONFLICT']);

export function createEvent({ trip, type, description, photoUri, coords, now = new Date(), id = uuid() }) {
  return {
    id,
    tripId: trip.tripId,
    driverId: trip.driverId,
    knownTripVersion: trip.version,
    type,
    occurredAt: now.toISOString(),
    latitude: coords?.latitude ?? null,
    longitude: coords?.longitude ?? null,
    description: description?.trim() || null,
    hasPhoto: Boolean(photoUri),
    photoUri: photoUri || null,
    synced: false,
  };
}

export function applyLocalTrip(trips, event) {
  return trips.flatMap((trip) => {
    if (String(trip.tripId) !== String(event.tripId)) {
      return [trip];
    }
    if (event.type === 'TRIP_STARTED') {
      return [{ ...trip, status: 'IN_PROGRESS' }];
    }
    if (event.type === 'TRIP_FINISHED') {
      return [{ ...trip, status: 'FINISHED' }];
    }
    return [trip];
  });
}

export function pendingEvents(queue) {
  return queue.filter((event) => !event.synced);
}

export function pendingPhotos(queue) {
  return queue.filter((event) => event.synced && event.hasPhoto && event.photoUri);
}

export function toPayload(events) {
  return events.map((event) => {
    const body = {
      id: event.id,
      tripId: event.tripId,
      driverId: event.driverId,
      knownTripVersion: event.knownTripVersion,
      type: event.type,
      occurredAt: event.occurredAt,
      hasPhoto: Boolean(event.hasPhoto),
    };
    if (event.latitude != null && event.longitude != null) {
      body.coordinates = { latitude: event.latitude, longitude: event.longitude };
    }
    if (event.description) {
      body.description = event.description;
    }
    return body;
  });
}

export function applyResults(queue, results) {
  const byId = new Map((results || []).map((result) => [result.eventId, result]));
  const notices = [];
  const next = [];
  for (const event of queue) {
    if (event.synced) {
      next.push(event);
      continue;
    }
    const result = byId.get(event.id);
    if (!result) {
      next.push(event);
      continue;
    }
    notices.push(result);
    if (result.result === 'REJECTED') {
      continue;
    }
    if (CONFIRMED.has(result.result)) {
      if (event.hasPhoto && event.photoUri) {
        next.push({ ...event, synced: true });
      }
      continue;
    }
    next.push(event);
  }
  return { queue: next, notices };
}

function uuid() {
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (char) => {
    const random = Math.floor(Math.random() * 16);
    const value = char === 'x' ? random : (random & 0x3) | 0x8;
    return value.toString(16);
  });
}
