import { useEffect, useMemo, useState, type FormEvent } from 'react';
import {
  changeBackofficeUserRole,
  assignOfficial,
  createBackofficeUser,
  getSession,
  listBackofficeUsers,
  listDirectory,
  messageOf,
  RequestError,
  resetBackofficeUserPassword,
  setBackofficeUserActive,
  updateBackofficeUserName,
} from '../api';
import { SearchIcon } from '../icons';
import { roleLabel } from '../labels';
import type { BackofficeUser, DirectoryPerson, Role } from '../types';

type AccountRow =
  | { key: string; kind: 'password'; user: BackofficeUser }
  | { key: string; kind: 'gubuy'; person: DirectoryPerson };

function pillClass(role: string | null): string {
  if (role === 'ADMIN') return 'role-pill role-pill-admin';
  if (role === 'AUTHORITY') return 'role-pill role-pill-authority';
  if (role === 'OFFICIAL') return 'role-pill role-pill-official';
  if (role === 'CITIZEN') return 'role-pill role-pill-citizen';
  if (role === 'DRIVER') return 'role-pill role-pill-driver';
  return 'role-pill role-pill-none';
}

function roleName(role: string | null): string {
  return role ? roleLabel(role) : 'Sin rol';
}

function takePassword(form: HTMLFormElement): string {
  const password = String(new FormData(form).get('password') ?? '');
  const input = form.elements.namedItem('password');
  if (input instanceof HTMLInputElement) {
    input.value = '';
  }
  return password;
}

function backofficeRole(value: string): 'AUTHORITY' | 'ADMIN' | null {
  return value === 'AUTHORITY' || value === 'ADMIN' ? value : null;
}

function personText(user: BackofficeUser): string {
  return `${user.fullName ?? ''} ${user.username}`.toLocaleLowerCase('es');
}

export function BackofficeUsersScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  const [users, setUsers] = useState<BackofficeUser[]>([]);
  const [people, setPeople] = useState<DirectoryPerson[]>([]);
  const [self, setSelf] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [query, setQuery] = useState('');
  const [roleFilter, setRoleFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [creating, setCreating] = useState(false);
  const [access, setAccess] = useState<'password' | 'gubuy'>('password');
  const [editingId, setEditingId] = useState<number | null>(null);
  const [selectedKey, setSelectedKey] = useState<string | null>(null);

  async function reload() {
    const [items, directory] = await Promise.all([listBackofficeUsers(), listDirectory()]);
    setUsers(items);
    setPeople(directory);
  }

  useEffect(() => {
    let active = true;
    Promise.all([listBackofficeUsers(), listDirectory(), getSession()])
      .then(([items, directory, session]) => {
        if (!active) {
          return;
        }
        setUsers(items);
        setPeople(directory);
        setSelf(session?.usuarioId ?? null);
      })
      .catch((err: unknown) => {
        if (!active) {
          return;
        }
        if (err instanceof RequestError && err.status === 401) {
          onSignedOut('La sesión venció. Entrá de nuevo.');
          return;
        }
        setError(messageOf(err, 'No se pudieron cargar los usuarios.'));
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [onSignedOut]);

  const rows = useMemo<AccountRow[]>(() => {
    const password: AccountRow[] = users.map((user) => ({ key: `password-${user.id}`, kind: 'password', user }));
    const gubuy: AccountRow[] = people.map((person, index) => ({
      key: `gubuy-${person.nationalId || `i${index}`}`,
      kind: 'gubuy',
      person,
    }));
    return [...password, ...gubuy];
  }, [users, people]);

  const unassigned = useMemo(
    () => rows.filter((row) => row.kind === 'gubuy' && !row.person.role),
    [rows],
  );

  const visible = useMemo(() => {
    const text = query.trim().toLocaleLowerCase('es');
    return rows.filter((row) => {
      const role = row.kind === 'password' ? row.user.role : (row.person.role ?? 'NONE');
      const active = row.kind === 'password' ? row.user.active : !row.person.pending;
      const haystack = row.kind === 'password'
        ? personText(row.user)
        : `${row.person.name ?? ''} ${row.person.nationalId ?? ''} ${row.person.companyName ?? ''}`.toLocaleLowerCase('es');
      if (text && !haystack.includes(text)) {
        return false;
      }
      if (roleFilter && role !== roleFilter) {
        return false;
      }
      if (statusFilter === 'active' && !active) {
        return false;
      }
      if (statusFilter === 'inactive' && active) {
        return false;
      }
      return true;
    });
  }, [rows, query, roleFilter, statusFilter]);

  const editing = users.find((user) => user.id === editingId) ?? null;

  async function run(action: () => Promise<unknown>, success: string): Promise<boolean> {
    setError(null);
    setNotice(null);
    try {
      await action();
      await reload();
      setNotice(success);
      return true;
    } catch (err) {
      if (err instanceof RequestError && err.status === 401) {
        onSignedOut('La sesión venció. Entrá de nuevo.');
        return false;
      }
      setError(messageOf(err, 'No se pudo completar la operación.'));
      return false;
    }
  }

  async function create(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
    const fullName = String(data.get('fullName') ?? '').trim();
    if (access === 'gubuy') {
      const nationalId = String(data.get('nationalId') ?? '').trim();
      const ok = await run(async () => {
        await assignOfficial({ nationalId, name: fullName });
        form.reset();
      }, 'Funcionario asignado.');
      if (ok) {
        setCreating(false);
      }
      return;
    }
    const role = backofficeRole(String(data.get('role') ?? ''));
    const username = String(data.get('username') ?? '').trim();
    const password = takePassword(form);
    if (!role) {
      setNotice(null);
      setError('El rol tiene que ser administrador o autoridad.');
      return;
    }
    const ok = await run(async () => {
      await createBackofficeUser({ username, fullName, password, role });
      form.reset();
    }, 'Usuario creado.');
    if (ok) {
      setCreating(false);
    }
  }

  function openEdit(user: BackofficeUser) {
    setEditingId(user.id);
    setSelectedKey(null);
    setCreating(false);
  }

  function showUnassigned() {
    setCreating(false);
    setEditingId(null);
    setQuery('');
    setStatusFilter('');
    setRoleFilter('NONE');
    setSelectedKey(unassigned[0]?.key ?? null);
  }

  const selected = rows.find((row) => row.kind === 'gubuy' && row.key === selectedKey);
  const selectedPerson = selected?.kind === 'gubuy' ? selected.person : null;

  return (
    <div className="users-board">
      <header className="users-head">
        <div>
          <h2>Usuarios y roles</h2>
          <p>Administradores, autoridades, funcionarios, ciudadanos y choferes.</p>
        </div>
        <div className="users-head-actions">
          <button type="button" className="users-shortcut" onClick={showUnassigned}>
            {unassigned.length === 1 ? '1 sin rol' : `${unassigned.length} sin rol`}
          </button>
          <button
            type="button"
            className="users-new"
            aria-expanded={creating}
            onClick={() => { setCreating((open) => !open); setEditingId(null); setSelectedKey(null); }}
          >
            + Nuevo usuario
          </button>
        </div>
      </header>

      {notice && <p className="ok">{notice}</p>}
      {error && <p className="error">{error}</p>}

      {creating && (
        <form className="users-panel" onSubmit={(event) => void create(event)}>
          <h3>Nuevo usuario</h3>
          <div className="users-panel-grid">
            <label>
              Ingresa con
              <select value={access} onChange={(event) => setAccess(event.target.value as 'password' | 'gubuy')}>
                <option value="password">Usuario y contraseña</option>
                <option value="gubuy">Keycloak</option>
              </select>
            </label>
            {access === 'password' ? (
              <>
                <label>
                  Usuario
                  <input name="username" maxLength={60} autoComplete="off" required />
                </label>
                <label>
                  Nombre
                  <input name="fullName" maxLength={200} autoComplete="off" />
                </label>
                <label>
                  Contraseña
                  <input type="password" name="password" autoComplete="new-password" required />
                </label>
                <label>
                  Rol
                  <select name="role" defaultValue="AUTHORITY" required>
                    <option value="AUTHORITY">Autoridad</option>
                    <option value="ADMIN">Administrador</option>
                  </select>
                </label>
              </>
            ) : (
              <>
                <label>
                  Cédula
                  <input name="nationalId" inputMode="numeric" autoComplete="off" required />
                </label>
                <label>
                  Nombre
                  <input name="fullName" maxLength={200} autoComplete="off" />
                </label>
                <label>
                  Rol
                  <input value="Funcionario" readOnly />
                </label>
              </>
            )}
          </div>
          <div className="users-panel-actions">
            <button type="submit">Crear</button>
            <button type="button" className="ghost" onClick={() => setCreating(false)}>Cancelar</button>
          </div>
        </form>
      )}

      <div className="users-tools">
        <div className="searchbox">
          <SearchIcon />
          <label className="sr" htmlFor="buscar-usuario">Buscar por nombre, usuario o cédula</label>
          <input
            id="buscar-usuario"
            type="search"
            value={query}
            placeholder="Buscar por nombre, usuario o cédula"
            onChange={(event) => setQuery(event.target.value)}
          />
        </div>
        <label className="users-filter">
          Rol
          <select value={roleFilter} onChange={(event) => setRoleFilter(event.target.value)}>
            <option value="">Todos</option>
            <option value="ADMIN">Administrador</option>
            <option value="AUTHORITY">Autoridad</option>
            <option value="OFFICIAL">Funcionario</option>
            <option value="CITIZEN">Ciudadano</option>
            <option value="DRIVER">Chofer</option>
            <option value="NONE">Sin rol</option>
          </select>
        </label>
        <label className="users-filter">
          Estado
          <select value={statusFilter} onChange={(event) => setStatusFilter(event.target.value)}>
            <option value="">Todos</option>
            <option value="active">Activo</option>
            <option value="inactive">Inactivo o pendiente</option>
          </select>
        </label>
      </div>

      {editing && (
        <EditPanel
          key={editing.id}
          user={editing}
          onClose={() => setEditingId(null)}
          onRun={run}
        />
      )}
      {selectedPerson && (
        <GubuyPanel
          person={selectedPerson}
          onClose={() => setSelectedKey(null)}
          onRun={run}
        />
      )}

      <div className="users-table">
        <table>
          <thead>
            <tr>
              <th>Persona</th>
              <th>Rol</th>
              <th>Ingresa con</th>
              <th>Estado</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            {loading && (
              <tr>
                <td colSpan={5}>Cargando…</td>
              </tr>
            )}
            {!loading && rows.length === 0 && (
              <tr>
                <td colSpan={5}>No hay usuarios.</td>
              </tr>
            )}
            {!loading && rows.length > 0 && visible.length === 0 && (
              <tr>
                <td colSpan={5}>Ningún usuario coincide con la búsqueda.</td>
              </tr>
            )}
            {visible.map((row) => {
              const role: Role | null = row.kind === 'password' ? row.user.role : row.person.role;
              const active = row.kind === 'password' ? row.user.active : !row.person.pending;
              const name = row.kind === 'password'
                ? (row.user.fullName || row.user.username)
                : (row.person.name || row.person.nationalId || 'Sin nombre');
              const detail = row.kind === 'password'
                ? row.user.username
                : [row.person.nationalId ? `CI ${row.person.nationalId}` : null, row.person.companyName].filter(Boolean).join(' · ');
              return (
                <tr key={row.key}>
                  <td>
                    <span className="users-person">
                      <strong>
                        {name}
                        {row.kind === 'password' && row.user.username === self && <span className="users-you"> (vos)</span>}
                      </strong>
                      {detail && <small>{detail}</small>}
                    </span>
                  </td>
                  <td>
                    <span className={pillClass(role)}>{roleName(role)}</span>
                  </td>
                  <td>{row.kind === 'password' ? 'Usuario y contraseña' : 'Keycloak'}</td>
                  <td>
                    <span className={active ? 'user-state user-state-on' : 'user-state user-state-off'}>
                      <i />
                      {row.kind === 'gubuy' && row.person.pending ? 'Pendiente' : active ? 'Activo' : 'Inactivo'}
                    </span>
                  </td>
                  <td>
                    {row.kind === 'password' ? (
                      <button
                        type="button"
                        className="users-edit"
                        aria-expanded={editingId === row.user.id}
                        onClick={() => openEdit(row.user)}
                      >
                        Editar
                      </button>
                    ) : (
                      <button
                        type="button"
                        className="users-edit"
                        aria-expanded={selectedKey === row.key}
                        onClick={() => { setSelectedKey(row.key); setEditingId(null); setCreating(false); }}
                      >
                        {row.person.role ? 'Ver' : 'Asignar rol'}
                      </button>
                    )}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
      {!loading && (
        <p className="users-count">
          {visible.length} de {rows.length} usuarios
        </p>
      )}
    </div>
  );
}

function GubuyPanel({
  person,
  onClose,
  onRun,
}: {
  person: DirectoryPerson;
  onClose: () => void;
  onRun: (action: () => Promise<unknown>, success: string) => Promise<boolean>;
}) {
  const canAssignOfficial = !person.role && Boolean(person.nationalId);

  return (
    <section className="users-panel">
      <h3>{person.name || person.nationalId || 'Usuario Keycloak'}</h3>
      <p>
        Entra con Keycloak
        {person.nationalId ? `, cédula ${person.nationalId}` : ''}.
        {person.companyName ? ` Empresa: ${person.companyName}.` : ''}
        {person.pending ? ' El rol se aplica cuando ingrese por primera vez.' : ''}
        {!person.role && !person.nationalId && ' No hay cédula para asignarle el rol.'}
        {(person.role === 'CITIZEN' || person.role === 'DRIVER') && ' El funcionario de la empresa cambia ese rol.'}
      </p>
      <div className="users-panel-actions">
        {canAssignOfficial && (
          <button
            type="button"
            onClick={() =>
              void onRun(async () => {
                const assigned = await assignOfficial({
                  nationalId: person.nationalId ?? '',
                  name: person.name ?? '',
                });
                onClose();
                return assigned;
              }, `Cédula ${person.nationalId}: ya es funcionario.`)
            }
          >
            Dar rol de funcionario
          </button>
        )}
        <button type="button" className="ghost" onClick={onClose}>Cerrar</button>
      </div>
    </section>
  );
}

function EditPanel({
  user,
  onClose,
  onRun,
}: {
  user: BackofficeUser;
  onClose: () => void;
  onRun: (action: () => Promise<unknown>, success: string) => Promise<boolean>;
}) {
  const [fullName, setFullName] = useState(user.fullName ?? '');
  const [role, setRole] = useState(user.role === 'ADMIN' ? 'ADMIN' : 'AUTHORITY');

  useEffect(() => {
    setFullName(user.fullName ?? '');
    setRole(user.role === 'ADMIN' ? 'ADMIN' : 'AUTHORITY');
  }, [user.fullName, user.role]);

  return (
    <section className="users-panel">
      <h3>Editar {user.fullName || user.username}</h3>
      <form
        className="users-panel-grid"
        onSubmit={(event) => {
          event.preventDefault();
          void onRun(() => updateBackofficeUserName(user.id, fullName), 'Nombre actualizado.');
        }}
      >
        <label>
          Nombre
          <input value={fullName} maxLength={200} onChange={(event) => setFullName(event.target.value)} />
        </label>
        <div className="users-panel-actions">
          <button type="submit">Guardar nombre</button>
        </div>
      </form>
      <form
        className="users-panel-grid"
        onSubmit={(event) => {
          event.preventDefault();
          const next = backofficeRole(role);
          if (!next) {
            return;
          }
          void onRun(() => changeBackofficeUserRole(user.id, next), 'Rol actualizado.');
        }}
      >
        <label>
          Rol
          <select value={role} onChange={(event) => setRole(event.target.value)}>
            <option value="AUTHORITY">Autoridad</option>
            <option value="ADMIN">Administrador</option>
          </select>
        </label>
        <div className="users-panel-actions">
          <button type="submit">Cambiar rol</button>
        </div>
      </form>
      <form
        className="users-panel-grid"
        onSubmit={(event) => {
          event.preventDefault();
          const password = takePassword(event.currentTarget);
          void onRun(() => resetBackofficeUserPassword(user.id, password), 'Contraseña restablecida.');
        }}
      >
        <label>
          Contraseña nueva
          <input type="password" name="password" autoComplete="new-password" required />
        </label>
        <div className="users-panel-actions">
          <button type="submit">Restablecer contraseña</button>
        </div>
      </form>
      <div className="users-panel-actions">
        <button
          type="button"
          onClick={() =>
            void onRun(
              () => setBackofficeUserActive(user.id, !user.active),
              user.active ? 'Usuario desactivado.' : 'Usuario activado.',
            )
          }
        >
          {user.active ? 'Desactivar' : 'Activar'}
        </button>
        <button type="button" className="ghost" onClick={onClose}>Cerrar</button>
      </div>
    </section>
  );
}
