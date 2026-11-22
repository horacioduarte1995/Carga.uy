// Contexto de traza W3C. El nodo y el central lo leen del header traceparent
// y siguen la misma traza (AC023). El flag 01 pide que se guarde.
export function traceHeaders() {
  return { traceparent: `00-${hex(16)}-${hex(8)}-01` };
}

function hex(bytes) {
  const buffer = new Uint8Array(bytes);
  const random = globalThis.crypto?.getRandomValues?.bind(globalThis.crypto);
  if (random) {
    random(buffer);
  } else {
    for (let i = 0; i < buffer.length; i += 1) {
      buffer[i] = Math.floor(Math.random() * 256);
    }
  }
  if (buffer.every((value) => value === 0)) {
    buffer[0] = 1;
  }
  return Array.from(buffer, (value) => value.toString(16).padStart(2, '0')).join('');
}
