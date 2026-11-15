import { useEffect, useState, type FormEvent } from 'react';
import {
  createPeripheralNode,
  listPeripheralNodes,
  messageOf,
  RequestError,
  updatePeripheralNode,
} from '../api';
import type { PeripheralNode, PeripheralNodeKind } from '../types';

interface FormState {
  kind: PeripheralNodeKind;
  name: string;
  baseUrl: string;
  apiKey: string;
  enabled: boolean;
}

const EMPTY: FormState = {
  kind: 'BALANZA',
  name: '',
  baseUrl: '',
  apiKey: '',
  enabled: true,
};

function labelOf(kind: PeripheralNodeKind): string {
  return kind === 'BALANZA' ? 'Balanzas' : 'Tracking';
}

// El administrador registra los nodos y la clave con la que el central se conecta.
// La balanza habilitada de menor id es la que se usa en la consulta siguiente.
export function PeripheralNodesScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  const [nodes, setNodes] = useState<PeripheralNode[]>([]);
  const [editing, setEditing] = useState<number | null>(null);
  const [form, setForm] = useState<FormState>(EMPTY);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    let active = true;
    listPeripheralNodes()
      .then((items) => {
        if (active) {
          setNodes(items);
        }
      })
      .catch((err: unknown) => fail(err, 'No se pudieron cargar los nodos.', active))
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [onSignedOut]);

  function fail(err: unknown, fallback: string, active = true) {
    if (!active) {
      return;
    }
    if (err instanceof RequestError && err.status === 401) {
      onSignedOut('La sesión venció. Entrá de nuevo.');
      return;
    }
    setError(messageOf(err, fallback));
  }

  function edit(node: PeripheralNode) {
    setEditing(node.id);
    setForm({
      kind: node.kind,
      name: node.name,
      baseUrl: node.baseUrl,
      apiKey: node.apiKey ?? '',
      enabled: node.enabled,
    });
    setNotice(null);
    setError(null);
  }

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSaving(true);
    setNotice(null);
    setError(null);
    try {
      if (editing == null) {
        await createPeripheralNode(form);
        setNotice('Nodo creado. Si es una balanza habilitada, el central la usa desde ahora.');
      } else {
        await updatePeripheralNode(editing, {
          name: form.name,
          baseUrl: form.baseUrl,
          apiKey: form.apiKey,
          enabled: form.enabled,
        });
        setNotice('Nodo actualizado.');
      }
      setNodes(await listPeripheralNodes());
      setEditing(null);
      setForm(EMPTY);
    } catch (err) {
      fail(err, 'No se pudo guardar el nodo.');
    } finally {
      setSaving(false);
    }
  }

  async function toggle(node: PeripheralNode) {
    setNotice(null);
    setError(null);
    const enabled = !node.enabled;
    try {
      await updatePeripheralNode(node.id, {
        name: node.name,
        baseUrl: node.baseUrl,
        apiKey: '',
        enabled,
      });
      setNodes(await listPeripheralNodes());
      if (editing === node.id) {
        setForm((current) => ({ ...current, enabled }));
      }
      setNotice(enabled ? `${node.name} quedó habilitada.` : `${node.name} quedó inhabilitada. El central deja de usarla.`);
    } catch (err) {
      fail(err, 'No se pudo cambiar el estado del nodo.');
    }
  }

  return (
    <div className="users-board">
      <header className="users-head">
        <div>
          <h2>Nodos periféricos</h2>
          <p>
            El central consulta la primera balanza habilitada. Tracking guarda la URL y una clave, que hoy el nodo no pide.
          </p>
        </div>
      </header>
      {notice && <p className="ok">{notice}</p>}
      {error && <p className="error">{error}</p>}
      {loading && <p>Cargando…</p>}
      {!loading && (
        <div className="users-table">
          <table>
            <thead>
              <tr>
                <th>Tipo</th>
                <th>Nombre</th>
                <th>URL</th>
                <th>Estado</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              {nodes.map((node) => (
                <tr key={node.id}>
                  <td>{labelOf(node.kind)}</td>
                  <td>{node.name}</td>
                  <td>{node.baseUrl}</td>
                  <td>
                    <span className={node.enabled ? 'user-state user-state-on' : 'user-state user-state-off'}>
                      <i />
                      {node.enabled ? 'Habilitada' : 'Inhabilitada'}
                    </span>
                  </td>
                  <td>
                    <div className="node-actions">
                      <button type="button" className="users-edit" onClick={() => edit(node)}>
                        Editar
                      </button>
                      <button type="button" className="users-edit" onClick={() => void toggle(node)}>
                        {node.enabled ? 'Inhabilitar' : 'Habilitar'}
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
              {nodes.length === 0 && (
                <tr>
                  <td colSpan={5}>No hay nodos cargados.</td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      )}
      <form className="users-panel" onSubmit={(event) => void save(event)}>
        <h3>{editing == null ? 'Nuevo nodo' : 'Editar nodo'}</h3>
        <div className="users-panel-grid">
          <label>
            Tipo
            <select
              value={form.kind}
              disabled={editing != null}
              onChange={(event) => setForm({ ...form, kind: event.target.value as PeripheralNodeKind })}
            >
              <option value="BALANZA">Balanzas</option>
              <option value="TRACKING">Tracking</option>
            </select>
          </label>
          <label>
            Nombre
            <input
              required
              maxLength={100}
              value={form.name}
              onChange={(event) => setForm({ ...form, name: event.target.value })}
            />
          </label>
          <label>
            URL
            <input
              required
              type="url"
              maxLength={300}
              value={form.baseUrl}
              onChange={(event) => setForm({ ...form, baseUrl: event.target.value })}
            />
          </label>
          <label>
            Clave
            <input
              type="password"
              autoComplete="off"
              maxLength={200}
              value={form.apiKey}
              onChange={(event) => setForm({ ...form, apiKey: event.target.value })}
            />
          </label>
        </div>
        <label className="check">
          <input
            type="checkbox"
            checked={form.enabled}
            onChange={(event) => setForm({ ...form, enabled: event.target.checked })}
          />
          Habilitada
        </label>
        <div className="users-panel-actions">
          <button type="submit" disabled={saving}>
            Guardar
          </button>
          {editing != null && (
            <button
              type="button"
              className="ghost"
              onClick={() => {
                setEditing(null);
                setForm(EMPTY);
              }}
            >
              Cancelar
            </button>
          )}
        </div>
      </form>
    </div>
  );
}
