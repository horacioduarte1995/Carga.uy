// El central público. El balanceador de Elastic ya sirve HTTPS (y manda HSTS).
// EXPO_PUBLIC_API_ROOT lo pisa, por ejemplo http://10.0.2.2:8080 en el emulador.
const CENTRAL = 'https://env-7286647.web.elasticloud.uy';

function origin(value, fallback) {
  let text = (value || fallback || '').trim().replace(/\/+$/, '');
  // Si alguien deja la URL vieja en http, el teléfono igual habla por HTTPS.
  text = text.replace(/^http:\/\/(env-7286647\.web\.elasticloud\.uy)/i, 'https://$1');
  return text;
}

export const API_ROOT = origin(process.env.EXPO_PUBLIC_API_ROOT, CENTRAL);

// El nodo de tracking no está detrás del central. EXPO_PUBLIC_TRACKING_URL lo pisa.
const TRACKING = 'https://nodo-tracking.onrender.com';

export const TRACKING_URL = origin(process.env.EXPO_PUBLIC_TRACKING_URL, TRACKING);
