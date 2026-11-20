import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { createVehicle, deleteVehicle, listVehicles, messageOf, RequestError, updateVehicle } from '../api';
import { Pager, slicePage } from '../pager';
import type { Vehicle, VehicleInput } from '../types';
import { kgFromTonnes, tonnesText } from '../units';

interface FormState {
  licensePlate: string;
  brand: string;
  model: string;
  tareTonnes: string;
  loadCapacityTonnes: string;
  configuration: string;
  pncNumber: string;
  pncValidUntil: string;
  itvValidUntil: string;
}

const emptyForm: FormState = {
  licensePlate: '',
  brand: '',
  model: '',
  tareTonnes: '',
  loadCapacityTonnes: '',
  configuration: '',
  pncNumber: '',
  pncValidUntil: '',
  itvValidUntil: '',
};

function fromVehicle(vehicle: Vehicle): FormState {
  return {
    licensePlate: vehicle.licensePlate,
    brand: vehicle.brand,
    model: vehicle.model,
    tareTonnes: tonnesText(vehicle.tareWeightKg),
    loadCapacityTonnes: tonnesText(vehicle.loadCapacityKg),
    configuration: vehicle.configuration ?? '',
    pncNumber: vehicle.pncNumber ?? '',
    pncValidUntil: vehicle.pncValidUntil ?? '',
    itvValidUntil: vehicle.itvValidUntil ?? '',
  };
}

function toInput(form: FormState): VehicleInput | string {
  const tareWeightKg = kgFromTonnes(form.tareTonnes);
  const loadCapacityKg = kgFromTonnes(form.loadCapacityTonnes);
  if (!Number.isFinite(tareWeightKg) || !Number.isFinite(loadCapacityKg)) {
    return 'El peso y la capacidad tienen que ser números.';
  }
  const optional = (value: string) => {
    const trimmed = value.trim();
    return trimmed ? trimmed : undefined;
  };
  return {
    licensePlate: form.licensePlate.trim(),
    brand: form.brand.trim(),
    model: form.model.trim(),
    tareWeightKg,
    loadCapacityKg,
    configuration: optional(form.configuration),
    pncNumber: optional(form.pncNumber),
    pncValidUntil: optional(form.pncValidUntil),
    itvValidUntil: optional(form.itvValidUntil),
  };
}

export function VehiclesScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  const [vehicles, setVehicles] = useState<Vehicle[]>([]);
  const [form, setForm] = useState<FormState>(emptyForm);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [plate, setPlate] = useState('');
  const [page, setPage] = useState(0);

  const rows = useMemo(() => {
    const needle = plate.trim().toLocaleLowerCase('es');
    if (!needle) {
      return vehicles;
    }
    return vehicles.filter((vehicle) => vehicle.licensePlate.toLocaleLowerCase('es').includes(needle));
  }, [vehicles, plate]);

  const visible = slicePage(rows, page);

  async function load() {
    setLoading(true);
    setError(null);
    try {
      setVehicles(await listVehicles());
    } catch (err) {
      if (err instanceof RequestError && err.status === 401) {
        onSignedOut('La sesión venció. Entrá de nuevo.');
        return;
      }
      setError(messageOf(err, 'No se pudieron cargar los vehículos.'));
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void load();
  }, []);

  function setField(name: keyof FormState, value: string) {
    setForm((current) => ({ ...current, [name]: value }));
  }

  async function save(event: FormEvent) {
    event.preventDefault();
    const input = toInput(form);
    if (typeof input === 'string') {
      setError(input);
      setNotice(null);
      return;
    }
    setError(null);
    try {
      if (editingId == null) {
        await createVehicle(input);
        setNotice('Vehículo dado de alta.');
      } else {
        await updateVehicle(editingId, input);
        setNotice('Vehículo actualizado.');
      }
      setForm(emptyForm);
      setEditingId(null);
      await load();
    } catch (err) {
      if (err instanceof RequestError && err.status === 401) {
        onSignedOut('La sesión venció. Entrá de nuevo.');
        return;
      }
      setNotice(null);
      setError(messageOf(err, 'No se pudo guardar.'));
    }
  }

  async function remove(vehicle: Vehicle) {
    if (!window.confirm(`Dar de baja ${vehicle.licensePlate}?`)) {
      return;
    }
    setError(null);
    setNotice(null);
    try {
      await deleteVehicle(vehicle.id);
      if (editingId === vehicle.id) {
        setForm(emptyForm);
        setEditingId(null);
      }
      setNotice('Vehículo dado de baja.');
      await load();
    } catch (err) {
      if (err instanceof RequestError && err.status === 401) {
        onSignedOut('La sesión venció. Entrá de nuevo.');
        return;
      }
      setError(messageOf(err, 'No se pudo dar de baja.'));
    }
  }

  return (
    <>
      <h2>{editingId == null ? 'Alta de vehículo' : `Modificar vehículo #${editingId}`}</h2>
      <form onSubmit={(event) => void save(event)}>
        <div className="grid">
          <label>
            Matrícula
            <input value={form.licensePlate} onChange={(event) => setField('licensePlate', event.target.value)} required maxLength={20} />
          </label>
          <label>
            Marca
            <input value={form.brand} onChange={(event) => setField('brand', event.target.value)} required maxLength={100} />
          </label>
          <label>
            Modelo
            <input value={form.model} onChange={(event) => setField('model', event.target.value)} required maxLength={100} />
          </label>
          <label>
            Peso del vehículo (t)
            <input type="number" min="0.001" step="0.001" value={form.tareTonnes} onChange={(event) => setField('tareTonnes', event.target.value)} required />
          </label>
          <label>
            Capacidad de carga (t)
            <input type="number" min="0.001" step="0.001" value={form.loadCapacityTonnes} onChange={(event) => setField('loadCapacityTonnes', event.target.value)} required />
          </label>
          <label>
            Configuración
            <input value={form.configuration} onChange={(event) => setField('configuration', event.target.value)} maxLength={100} />
          </label>
          <label>
            Número de permiso
            <input value={form.pncNumber} onChange={(event) => setField('pncNumber', event.target.value)} maxLength={50} />
          </label>
          <label>
            Permiso vigente hasta
            <input type="date" value={form.pncValidUntil} onChange={(event) => setField('pncValidUntil', event.target.value)} />
          </label>
          <label>
            ITV vigente hasta
            <input type="date" value={form.itvValidUntil} onChange={(event) => setField('itvValidUntil', event.target.value)} />
          </label>
        </div>
        <div className="actions">
          <button type="submit">{editingId == null ? 'Dar de alta' : 'Guardar cambios'}</button>
          {editingId != null && (
            <button
              type="button"
              onClick={() => {
                setEditingId(null);
                setForm(emptyForm);
              }}
            >
              Cancelar
            </button>
          )}
        </div>
      </form>

      <h2>Vehículos de la empresa</h2>
      <div className="list-tools">
        <label>
          Buscar por matrícula
          <input
            type="search"
            value={plate}
            onChange={(event) => {
              setPlate(event.target.value);
              setPage(0);
            }}
          />
        </label>
      </div>
      <table>
        <thead>
          <tr>
            <th>Matrícula</th>
            <th>Marca</th>
            <th>Modelo</th>
            <th>Peso (t)</th>
            <th>Capacidad (t)</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          {loading && (
            <tr>
              <td colSpan={6}>Cargando…</td>
            </tr>
          )}
          {!loading && vehicles.length === 0 && (
            <tr>
              <td colSpan={6}>No hay vehículos cargados.</td>
            </tr>
          )}
          {!loading && vehicles.length > 0 && rows.length === 0 && (
            <tr>
              <td colSpan={6}>Ningún vehículo coincide con esa matrícula.</td>
            </tr>
          )}
          {!loading &&
            visible.map((vehicle) => (
              <tr key={vehicle.id}>
                <td>{vehicle.licensePlate}</td>
                <td>{vehicle.brand}</td>
                <td>{vehicle.model}</td>
                <td>{tonnesText(vehicle.tareWeightKg)}</td>
                <td>{tonnesText(vehicle.loadCapacityKg)}</td>
                <td>
                  <button
                    type="button"
                    onClick={() => {
                      setEditingId(vehicle.id);
                      setForm(fromVehicle(vehicle));
                      setNotice(null);
                      setError(null);
                    }}
                  >
                    Modificar
                  </button>
                  <button type="button" onClick={() => void remove(vehicle)}>
                    Baja
                  </button>
                </td>
              </tr>
            ))}
        </tbody>
      </table>
      <Pager page={page} total={rows.length} onPage={setPage} />
      {notice && <p className="ok">{notice}</p>}
      {error && <p className="error">{error}</p>}
    </>
  );
}
