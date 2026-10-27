import { useEffect, useState, type FormEvent } from 'react';
import { createWaybill, listCargoTypes, listIndustries, listLocalities, messageOf, RequestError } from '../api';
import type { Locality, NamedRef } from '../types';

interface FormState {
  industryId: string;
  cargoTypeId: string;
  volume: string;
  tripDate: string;
  origin: string;
  destination: string;
}

const emptyForm: FormState = {
  industryId: '',
  cargoTypeId: '',
  volume: '',
  tripDate: '',
  origin: '',
  destination: '',
};

// "Young (Río Negro)", pero "Montevideo" y no "Montevideo (Montevideo)"
function localityLabel(locality: Locality) {
  return locality.name === locality.department ? locality.name : `${locality.name} (${locality.department})`;
}

export function NewWaybillScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  const [industries, setIndustries] = useState<NamedRef[]>([]);
  const [cargoTypes, setCargoTypes] = useState<NamedRef[]>([]);
  const [localities, setLocalities] = useState<Locality[]>([]);
  const [form, setForm] = useState<FormState>(emptyForm);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    let active = true;
    Promise.all([listIndustries(), listCargoTypes(), listLocalities()])
      .then(([industryList, cargoList, localityList]) => {
        if (!active) {
          return;
        }
        setIndustries(industryList);
        setCargoTypes(cargoList);
        // Orden alfabético en español: la base pone "Río Branco" después de "Rosario"
        setLocalities([...localityList].sort((a, b) => a.name.localeCompare(b.name, 'es')));
      })
      .catch((err: unknown) => {
        if (!active) {
          return;
        }
        if (err instanceof RequestError && err.status === 401) {
          onSignedOut(messageOf(err, 'La sesión venció. Entrá de nuevo.'));
          return;
        }
        setError(messageOf(err, 'No se pudieron cargar los catálogos.'));
      });
    return () => {
      active = false;
    };
  }, [onSignedOut]);

  function setField(name: keyof FormState, value: string) {
    setForm((current) => ({ ...current, [name]: value }));
  }

  async function save(event: FormEvent, action: 'save' | 'assign') {
    event.preventDefault();
    const volume = Number(form.volume.replace(',', '.'));
    if (!Number.isFinite(volume) || volume <= 0) {
      setError('El volumen debe ser mayor a cero.');
      return;
    }
    setSaving(true);
    setError(null);
    try {
      const created = await createWaybill({
        industryId: Number(form.industryId),
        cargoTypeId: Number(form.cargoTypeId),
        volume,
        tripDate: form.tripDate,
        origin: form.origin.trim(),
        destination: form.destination.trim(),
      });
      window.location.hash =
        action === 'assign' ? `#/guias/asignar?id=${created.id}` : `#/guias?created=${created.id}`;
    } catch (err) {
      if (err instanceof RequestError && err.status === 401) {
        onSignedOut(messageOf(err, 'La sesión venció. Entrá de nuevo.'));
        return;
      }
      setError(messageOf(err, 'No se pudo crear la guía.'));
    } finally {
      setSaving(false);
    }
  }

  return (
    <>
      <p>
        <a href="#/guias">Volver al listado</a>
      </p>
      <h2>Alta de guía (CUC-05)</h2>
      {error && <p className="error">{error}</p>}
      <form
        onSubmit={(event) => {
          const submitter = (event.nativeEvent as SubmitEvent).submitter;
          const action = submitter instanceof HTMLButtonElement && submitter.value === 'assign' ? 'assign' : 'save';
          void save(event, action);
        }}
      >
        <label>
          Rubro del cliente
          <select value={form.industryId} onChange={(event) => setField('industryId', event.target.value)} required>
            <option value="">-- seleccionar --</option>
            {industries.map((industry) => (
              <option key={industry.id} value={industry.id}>
                {industry.name}
              </option>
            ))}
          </select>
        </label>
        <label>
          Tipo de carga
          <select value={form.cargoTypeId} onChange={(event) => setField('cargoTypeId', event.target.value)} required>
            <option value="">-- seleccionar --</option>
            {cargoTypes.map((cargoType) => (
              <option key={cargoType.id} value={cargoType.id}>
                {cargoType.name}
              </option>
            ))}
          </select>
        </label>
        <label>
          Volumen (kg)
          <input
            type="number"
            step="0.01"
            min="0.01"
            required
            value={form.volume}
            onChange={(event) => setField('volume', event.target.value)}
          />
        </label>
        <label>
          Fecha del viaje
          <input type="date" required value={form.tripDate} onChange={(event) => setField('tripDate', event.target.value)} />
        </label>
        {/* De una lista y no texto libre: el central necesita las coordenadas para el desvío de ruta */}
        <label>
          Origen
          <select value={form.origin} onChange={(event) => setField('origin', event.target.value)} required>
            <option value="">-- seleccionar --</option>
            {localities.map((locality) => (
              <option key={locality.id} value={locality.name}>
                {localityLabel(locality)}
              </option>
            ))}
          </select>
        </label>
        <label>
          Destino
          <select value={form.destination} onChange={(event) => setField('destination', event.target.value)} required>
            <option value="">-- seleccionar --</option>
            {localities.map((locality) => (
              <option key={locality.id} value={locality.name}>
                {localityLabel(locality)}
              </option>
            ))}
          </select>
        </label>
        <div className="actions">
          <button type="submit" name="action" value="save" disabled={saving}>
            Guardar sin asignar (A2)
          </button>
          <button type="submit" name="action" value="assign" disabled={saving}>
            Crear y asignar ahora (A1)
          </button>
        </div>
      </form>
    </>
  );
}
