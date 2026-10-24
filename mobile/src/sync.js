import { uploadIncidentPhoto, sendTripEvents } from './api';
import { applyResults, pendingEvents, pendingPhotos } from './queue';

export async function synchronize(token, queue) {
  let next = queue;
  const notices = [];
  const pending = pendingEvents(queue).slice(0, 100);
  if (pending.length > 0) {
    try {
      const results = await sendTripEvents(token, pending);
      const applied = applyResults(next, results);
      next = applied.queue;
      notices.push(...applied.notices);
    } catch (err) {
      if (err.status === 401) {
        return { queue: next, notices, unauthorized: true };
      }
      return { queue: next, notices, unauthorized: false, error: err.message || 'No se pudo enviar la cola.' };
    }
  }

  for (const event of pendingPhotos(next)) {
    try {
      await uploadIncidentPhoto(token, event.id, event.photoUri);
      next = next.filter((item) => item.id !== event.id);
    } catch (err) {
      if (err.status === 401) {
        return { queue: next, notices, unauthorized: true };
      }
      if (err.status === 404 || err.status === 409 || err.status === 413) {
        next = next.filter((item) => item.id !== event.id);
      }
    }
  }

  return { queue: next, notices, unauthorized: false };
}
