import { useEffect, useState, type FormEvent } from 'react';
import { getInspectionParameters, messageOf, RequestError, updateInspectionParameters } from '../api';
import type { InspectionParameters } from '../types';

interface FormState {
  defenseDeadlineDays: string;
  excessWeightTolerancePercent: string;
  routeDeviationToleranceMeters: string;
}

function formOf(parameters: InspectionParameters): FormState {
  return {
    defenseDeadlineDays: String(parameters.defenseDeadlineDays),
    excessWeightTolerancePercent: String(parameters.excessWeightTolerancePercent),
    routeDeviationToleranceMeters: String(parameters.routeDeviationToleranceMeters),
  };
}

// "12,5" y "12.5" valen lo mismo; vacío o texto no es un número
function numberOf(value: string): number {
  return value.trim() === '' ? Number.NaN : Number(value.replace(',', '.'));
}

function lastChange(parameters: InspectionParameters): string {
  if (!parameters.updatedBy || !parameters.updatedAt) {
    return 'Nunca se cambiaron: son los valores por defecto.';
  }
  const when = new Date(parameters.updatedAt).toLocaleString('es-UY', {
    timeZone: 'America/Montevideo',
    dateStyle: 'short',
    timeStyle: 'short',
  });
  return `Último cambio: ${parameters.updatedBy}, el ${when}`;
}

// RF-14: el administrador cambia los parámetros de fiscalización sin redesplegar. El motor del
// CUC-02 los lee en cada posición o pesaje, así que valen desde el hecho siguiente.
export function InspectionParametersScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  const [parameters, setParameters] = useState<InspectionParameters | null>(null);
  const [form, setForm] = useState<FormState | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    let active = true;
    getInspectionParameters()
      .then((current) => {
        if (active) {
          setParameters(current);
          setForm(formOf(current));
        }
      })
      .catch((err: unknown) => {
        if (!active) {
          return;
        }
        if (err instanceof RequestError && err.status === 401) {
          onSignedOut('La sesión venció. Entrá de nuevo.');
          return;
        }
        setError(messageOf(err, 'No se pudieron cargar los parámetros.'));
      });
    return () => {
      active = false;
    };
  }, [onSignedOut]);

  function setField(name: keyof FormState, value: string) {
    setForm((current) => (current ? { ...current, [name]: value } : current));
  }

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!form) {
      return;
    }
    setSaving(true);
    setError(null);
    setNotice(null);
    try {
      const saved = await updateInspectionParameters({
        defenseDeadlineDays: numberOf(form.defenseDeadlineDays),
        excessWeightTolerancePercent: numberOf(form.excessWeightTolerancePercent),
        routeDeviationToleranceMeters: numberOf(form.routeDeviationToleranceMeters),
      });
      setParameters(saved);
      setForm(formOf(saved));
      setNotice('Parámetros guardados. La fiscalización automática los usa desde ahora.');
    } catch (err) {
      if (err instanceof RequestError && err.status === 401) {
        onSignedOut('La sesión venció. Entrá de nuevo.');
        return;
      }
      setError(messageOf(err, 'No se pudieron guardar los parámetros.'));
    } finally {
      setSaving(false);
    }
  }

  return (
    <>
      <h2>Parámetros de fiscalización</h2>
      {notice && <p className="ok">{notice}</p>}
      {error && <p className="error">{error}</p>}
      {!form && !error && <p>Cargando…</p>}
      {form && parameters && (
        <form onSubmit={(event) => void save(event)}>
          <label>
            Plazo de descargo (días)
            <input
              type="number"
              min={1}
              max={60}
              step={1}
              required
              value={form.defenseDeadlineDays}
              onChange={(event) => setField('defenseDeadlineDays', event.target.value)}
            />
          </label>
          <label>
            Tolerancia de exceso de carga (%), sobre el peso del vehículo más su capacidad declarada
            <input
              type="number"
              min={0}
              max={50}
              step="any"
              required
              value={form.excessWeightTolerancePercent}
              onChange={(event) => setField('excessWeightTolerancePercent', event.target.value)}
            />
          </label>
          <label>
            Tolerancia de desvío de ruta (metros), desde la ruta prevista de la guía
            <input
              type="number"
              min={50}
              max={50000}
              step="any"
              required
              value={form.routeDeviationToleranceMeters}
              onChange={(event) => setField('routeDeviationToleranceMeters', event.target.value)}
            />
          </label>
          <p>{lastChange(parameters)}</p>
          <div className="actions">
            <button type="submit" disabled={saving}>
              Guardar
            </button>
          </div>
        </form>
      )}
    </>
  );
}
