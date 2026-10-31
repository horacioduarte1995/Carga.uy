import { useEffect, useState, type FormEvent } from 'react';
import { createWaybill, listCargoTypes, listIndustries, listLocalities, messageOf, RequestError, searchAddresses } from '../api';
import type { AddressMatch, Locality, NamedRef } from '../types';
import { kgFromTonnes } from '../units';

interface FormState {
  industryId: string;
  cargoTypeId: string;
  volume: string;
  tripDate: string;
  origin: string;
  destination: string;
  originAddress: string;
  destinationAddress: string;
  originHit: AddressMatch | null;
  destinationHit: AddressMatch | null;
}

const emptyForm: FormState = {
  industryId: '',
  cargoTypeId: '',
  volume: '',
  tripDate: '',
  origin: '',
  destination: '',
  originAddress: '',
  destinationAddress: '',
  originHit: null,
  destinationHit: null,
};

function departmentsOf(localities: Locality[]): string[] {
  return [...new Set(localities.map((locality) => locality.department))].sort((a, b) => a.localeCompare(b, 'es'));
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

  function setLocality(name: 'origin' | 'destination', value: string) {
    const hit = name === 'origin' ? 'originHit' : 'destinationHit';
    setForm((current) => ({ ...current, [name]: value, [hit]: null }));
  }

  function setAddress(name: 'origin' | 'destination', value: string) {
    const address = name === 'origin' ? 'originAddress' : 'destinationAddress';
    const hit = name === 'origin' ? 'originHit' : 'destinationHit';
    setForm((current) => ({ ...current, [address]: value, [hit]: null }));
  }

  function pickAddress(name: 'origin' | 'destination', hit: AddressMatch) {
    const address = name === 'origin' ? 'originAddress' : 'destinationAddress';
    const key = name === 'origin' ? 'originHit' : 'destinationHit';
    const text = hit.label.length > 200 ? hit.label.slice(0, 200) : hit.label;
    setForm((current) => ({ ...current, [address]: text, [key]: hit }));
  }

  async function save(event: FormEvent, action: 'save' | 'assign') {
    event.preventDefault();
    const volume = kgFromTonnes(form.volume);
    if (!Number.isFinite(volume) || volume <= 0) {
      setError('El volumen debe ser mayor a cero.');
      return;
    }
    if (!form.originHit || !form.destinationHit) {
      setError('Elegí una dirección de la lista, en el origen y en el destino.');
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
        originAddress: form.originAddress.trim(),
        destinationAddress: form.destinationAddress.trim(),
        originLatitude: form.originHit.latitude,
        originLongitude: form.originHit.longitude,
        destinationLatitude: form.destinationHit.latitude,
        destinationLongitude: form.destinationHit.longitude,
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
          Volumen (t)
          <input
            type="number"
            step="0.001"
            min="0.001"
            required
            value={form.volume}
            onChange={(event) => setField('volume', event.target.value)}
          />
        </label>
        <label>
          Fecha del viaje
          <input type="date" required value={form.tripDate} onChange={(event) => setField('tripDate', event.target.value)} />
        </label>
        <label>
          Departamento de origen
          <select value={form.origin} onChange={(event) => setLocality('origin', event.target.value)} required>
            <option value="">-- seleccionar --</option>
            {departmentsOf(localities).map((department) => (
              <option key={department} value={department}>
                {department}
              </option>
            ))}
          </select>
        </label>
        <AddressLookup
          label="Dirección de origen"
          localityName={form.origin}
          value={form.originAddress}
          hit={form.originHit}
          onChange={(value) => setAddress('origin', value)}
          onPick={(hit) => pickAddress('origin', hit)}
          onSignedOut={onSignedOut}
        />
        <label>
          Departamento de destino
          <select value={form.destination} onChange={(event) => setLocality('destination', event.target.value)} required>
            <option value="">-- seleccionar --</option>
            {departmentsOf(localities).map((department) => (
              <option key={department} value={department}>
                {department}
              </option>
            ))}
          </select>
        </label>
        <AddressLookup
          label="Dirección de destino"
          localityName={form.destination}
          value={form.destinationAddress}
          hit={form.destinationHit}
          onChange={(value) => setAddress('destination', value)}
          onPick={(hit) => pickAddress('destination', hit)}
          onSignedOut={onSignedOut}
        />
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

function AddressLookup({
  label,
  localityName,
  value,
  hit,
  onChange,
  onPick,
  onSignedOut,
}: {
  label: string;
  localityName: string;
  value: string;
  hit: AddressMatch | null;
  onChange: (value: string) => void;
  onPick: (hit: AddressMatch) => void;
  onSignedOut: (message?: string) => void;
}) {
  const [hits, setHits] = useState<AddressMatch[]>([]);
  const [searching, setSearching] = useState(false);
  const [searched, setSearched] = useState(false);
  const [lookupError, setLookupError] = useState<string | null>(null);

  useEffect(() => {
    if (hit) {
      setHits([]);
      setSearched(false);
      setLookupError(null);
      setSearching(false);
      return;
    }
    const query = value.trim();
    if (!localityName || query.length < 3) {
      setHits([]);
      setSearched(false);
      setLookupError(null);
      setSearching(false);
      return;
    }
    let active = true;
    setSearching(true);
    setLookupError(null);
    const handle = window.setTimeout(() => {
      searchAddresses(localityName, query)
        .then((found) => {
          if (!active) {
            return;
          }
          setHits(found);
          setSearched(true);
        })
        .catch((err: unknown) => {
          if (!active) {
            return;
          }
          if (err instanceof RequestError && err.status === 401) {
            onSignedOut(messageOf(err, 'La sesión venció. Entrá de nuevo.'));
            return;
          }
          setHits([]);
          setSearched(false);
          setLookupError(messageOf(err, 'No se pudo buscar la dirección.'));
        })
        .finally(() => {
          if (active) {
            setSearching(false);
          }
        });
    }, 800);
    return () => {
      active = false;
      window.clearTimeout(handle);
    };
  }, [value, localityName, hit, onSignedOut]);

  return (
    <>
      <label>
        {label}
        <input
          type="text"
          required
          maxLength={200}
          placeholder="Calle y número"
          value={value}
          onChange={(event) => onChange(event.target.value)}
          autoComplete="off"
        />
      </label>
      {!localityName && <p className="hint">Elegí el departamento para buscar la dirección.</p>}
      {searching && <p className="hint">Buscando en el mapa…</p>}
      {lookupError && <p className="hint bad">{lookupError}</p>}
      {searched && hits.length === 0 && !lookupError && (
        <p className="hint bad">No hay una dirección con ese texto en {localityName}.</p>
      )}
      {hits.length > 0 && (
        <ul className="suggestions">
          {hits.map((item) => (
            <li key={`${item.latitude},${item.longitude}`}>
              <button type="button" onClick={() => onPick(item)}>
                {item.label}
              </button>
            </li>
          ))}
        </ul>
      )}
      {hit && <p className="hint">Dirección encontrada.</p>}
    </>
  );
}
