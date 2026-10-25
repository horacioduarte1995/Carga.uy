import { useEffect, useState, type FormEvent } from 'react';
import { createVehicle, deleteVehicle, devLogin, listVehicles, RequestError, updateVehicle } from './api';
import type { Vehicle, VehicleInput } from './types';

interface FormState {
  licensePlate: string;
  brand: string;
  model: string;
  tareWeightKg: string;
  loadCapacityKg: string;
  configuration: string;
  pncNumber: string;
  pncValidUntil: string;
  itvValidUntil: string;
}

const emptyForm: FormState = {
  licensePlate: '',
  brand: '',
  model: '',
  tareWeightKg: '',
  loadCapacityKg: '',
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
    tareWeightKg: String(vehicle.tareWeightKg),
    loadCapacityKg: String(vehicle.loadCapacityKg),
    configuration: vehicle.configuration ?? '',
    pncNumber: vehicle.pncNumber ?? '',
    pncValidUntil: vehicle.pncValidUntil ?? '',
    itvValidUntil: vehicle.itvValidUntil ?? '',
  };
}

function toInput(form: FormState): VehicleInput | string {
  const tareWeightKg = Number(form.tareWeightKg);
  const loadCapacityKg = Number(form.loadCapacityKg);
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

export function App() {
  const [vehicles, setVehicles] = useState<Vehicle[]>([]);
  const [form, setForm] = useState<FormState>(emptyForm);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [signedIn, setSignedIn] = useState(false);
  const [loading, setLoading] = useState(true);

  async function load() {
    setLoading(true);
    setError(null);
    try {
      setVehicles(await listVehicles());
      setSignedIn(true);
    } catch (err) {
      if (err instanceof RequestError && err.status === 401) {
        setSignedIn(false);
        setVehicles([]);
      } else {
        setError(err instanceof Error ? err.message : 'No se pudieron cargar los vehículos.');
      }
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

  async function signIn(perfil: 'ciudadano-a' | 'ciudadano-b') {
    setError(null);
    setNotice(null);
    try {
      await devLogin(perfil);
      setForm(emptyForm);
      setEditingId(null);
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudo iniciar sesión.');
    }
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
      setNotice(null);
      setError(err instanceof Error ? err.message : 'No se pudo guardar.');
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
      setError(err instanceof Error ? err.message : 'No se pudo dar de baja.');
    }
  }

  return (
    <>
      <header>
        <h1>carga.uy</h1>
        <p className="muted">Frontoffice de empresa — vehículos</p>
      </header>
      <main>
        {!signedIn && !loading && (
          <section>
            <h2>Ingresar</h2>
            <p>El acceso de producción es con gub.uy. En desarrollo se puede entrar con un perfil de prueba.</p>
            <button type="button" onClick={() => void signIn('ciudadano-a')}>
              Ciudadano empresa A
            </button>
            <button type="button" onClick={() => void signIn('ciudadano-b')}>
              Ciudadano empresa B
            </button>
          </section>
        )}

        {signedIn && (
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
                  Peso del vehículo (kg)
                  <input type="number" min="1" step="1" value={form.tareWeightKg} onChange={(event) => setField('tareWeightKg', event.target.value)} required />
                </label>
                <label>
                  Capacidad de carga (kg)
                  <input type="number" min="1" step="1" value={form.loadCapacityKg} onChange={(event) => setField('loadCapacityKg', event.target.value)} required />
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
            <table>
              <thead>
                <tr>
                  <th>Matrícula</th>
                  <th>Marca</th>
                  <th>Modelo</th>
                  <th>Peso (kg)</th>
                  <th>Capacidad (kg)</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                {vehicles.length === 0 && (
                  <tr>
                    <td colSpan={6}>No hay vehículos cargados.</td>
                  </tr>
                )}
                {vehicles.map((vehicle) => (
                  <tr key={vehicle.id}>
                    <td>{vehicle.licensePlate}</td>
                    <td>{vehicle.brand}</td>
                    <td>{vehicle.model}</td>
                    <td>{vehicle.tareWeightKg}</td>
                    <td>{vehicle.loadCapacityKg}</td>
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
          </>
        )}

        {notice && <p className="ok">{notice}</p>}
        {error && <p className="error">{error}</p>}
      </main>
    </>
  );
}
